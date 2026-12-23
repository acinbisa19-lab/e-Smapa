package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.remote.CloudSyncRepository
import com.example.data.repository.AttendanceRepository
import com.example.ui.ESmapaApp
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.signOutFromGoogle
import com.example.ui.theme.ESmapaTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.util.ConnectivityObserver
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private lateinit var connectivityObserver: ConnectivityObserver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getInstance(applicationContext)
        val repository = AttendanceRepository(database)
        val settingsStore = SettingsDataStore(applicationContext)
        val cloudSyncRepository = CloudSyncRepository(applicationContext)
        val credentialManager = CredentialManager.create(applicationContext)
        connectivityObserver = ConnectivityObserver(applicationContext)
        connectivityObserver.start()

        setContent {
            val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.local.AppSettings()
            )
            val isConnected by connectivityObserver.isConnected.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            ESmapaTheme(themeMode = settings.themeMode) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        isConnected = isConnected,
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    val uid = user.uid
                    key(uid) {
                        val userViewModel: MainViewModel = viewModel(
                            key = uid,
                            factory = MainViewModel.provideFactory(
                                repository = repository,
                                settingsStore = settingsStore,
                                isConnected = connectivityObserver.isConnected,
                                cloudSyncRepository = cloudSyncRepository,
                                currentUserId = uid,
                                userEmail = user.email.orEmpty(),
                                userDisplayName = user.displayName.orEmpty(),
                                appContext = applicationContext
                            )
                        )
                        ESmapaApp(
                            viewModel = userViewModel,
                            onSignOut = {
                                userViewModel.backupAndSignOut {
                                    signOutFromGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = {
                                            currentUser = null
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (::connectivityObserver.isInitialized) {
            connectivityObserver.start()
        }
    }

    override fun onStop() {
        super.onStop()
        if (::connectivityObserver.isInitialized) {
            connectivityObserver.stop()
        }
    }
}
