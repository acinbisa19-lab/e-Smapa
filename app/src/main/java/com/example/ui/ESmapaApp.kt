package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.ConnectivityStatusBadge
import com.example.ui.components.SchoolLogoImage
import com.example.ui.navigation.AppDestination
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.ClassScreen
import com.example.ui.screens.GradeScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentScreen
import com.example.ui.screens.TeacherSubjectScreen
import com.example.ui.theme.SmapaBlue
import com.example.ui.theme.SmapaBlueDark
import com.example.ui.theme.SmapaSky
import com.example.ui.viewmodel.MainViewModel
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ESmapaApp(
    viewModel: MainViewModel,
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val students by viewModel.students.collectAsStateWithLifecycle()
    val teacherSubjects by viewModel.teacherSubjects.collectAsStateWithLifecycle()
    val attendanceDetails by viewModel.attendanceDetails.collectAsStateWithLifecycle()
    val gradeDetails by viewModel.gradeDetails.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboardState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val gradeState by viewModel.gradeState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val showAutoRestorePrompt by viewModel.showAutoRestorePrompt.collectAsStateWithLifecycle()
    val pendingRestorePreview by viewModel.pendingRestorePreview.collectAsStateWithLifecycle()
    val pendingAttendanceImport by viewModel.pendingAttendanceImport.collectAsStateWithLifecycle()
    val pendingStudentImport by viewModel.pendingStudentImport.collectAsStateWithLifecycle()
    val pendingGradeImport by viewModel.pendingGradeImport.collectAsStateWithLifecycle()

    var showExitDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = AppDestination.fromRoute(navBackStackEntry?.destination?.route)

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateTo(dest: AppDestination) {
        if (currentDestination != dest) {
            navController.navigate(dest.route) {
                popUpTo(AppDestination.BERANDA.route) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
        scope.launch { drawerState.close() }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    // Branded Drawer Header with Profile Photo as aesthetic background
                    val drawerPhotoFile = remember(settings.profilePhotoPath) {
                        if (settings.profilePhotoPath.isNotBlank()) {
                            File(settings.profilePhotoPath).takeIf { it.exists() && it.length() > 0L }
                        } else null
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(listOf(SmapaBlueDark, SmapaBlue, SmapaSky))
                            )
                    ) {
                        if (drawerPhotoFile != null) {
                            AsyncImage(
                                model = drawerPhotoFile,
                                contentDescription = if (settings.teacherName.isNotBlank()) {
                                    "Latar foto profil ${settings.teacherName}"
                                } else "Latar foto profil pengguna",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                SmapaBlueDark.copy(alpha = 0.88f),
                                                SmapaBlueDark.copy(alpha = 0.68f),
                                                SmapaBlue.copy(alpha = 0.42f)
                                            )
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                SmapaBlueDark.copy(alpha = 0.45f)
                                            )
                                        )
                                    )
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 22.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SchoolLogoImage(logoPath = settings.logoPath, size = 42.dp)
                                Surface(
                                    modifier = Modifier.size(42.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    shadowElevation = 1.dp
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.logo_smapa_inspiratif),
                                        contentDescription = stringResource(R.string.cd_smapa_logo),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "e-Smapa",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White
                            )
                            Text(
                                text = settings.schoolName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = settings.teacherName,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (cloudSyncState.email.isNotBlank()) {
                                Text(
                                    text = cloudSyncState.email,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            ConnectivityStatusBadge(isConnected = isConnected, darkSurface = true)
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    AppDestination.entries.forEach { dest ->
                        val selected = currentDestination == dest
                        NavigationDrawerItem(
                            label = {
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            },
                            selected = selected,
                            onClick = { navigateTo(dest) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag("drawer_item_${dest.route}")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = "Ganti Akun / Logout",
                                style = MaterialTheme.typography.titleSmall
                            )
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showSignOutDialog = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Ganti Akun / Logout"
                            )
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .testTag("drawer_item_sign_out")
                    )

                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = stringResource(R.string.menu_keluar),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showExitDialog = true
                        },
                        icon = {
                            Icon(
                                imageVector = AppDestination.exitIcon,
                                contentDescription = stringResource(R.string.menu_keluar),
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .testTag("drawer_item_exit")
                    )

                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            val showAcademicYear = currentDestination in setOf(
                                AppDestination.ABSENSI,
                                AppDestination.PENILAIAN,
                                AppDestination.REKAP,
                                AppDestination.SISWA,
                                AppDestination.KELAS
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (currentDestination == AppDestination.BERANDA) "e-Smapa" else currentDestination.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (showAcademicYear && settings.academicYear.isNotBlank()) {
                                    Text(
                                        text = "TA ${settings.academicYear}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("topbar_academic_year_label")
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = stringResource(R.string.cd_menu_button)
                                )
                            }
                        },
                        actions = {
                            Box(modifier = Modifier.padding(end = 10.dp)) {
                                ConnectivityStatusBadge(isConnected = isConnected, compact = true)
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            AppDestination.entries
                                .filter { it.showInBottomBar }
                                .forEach { dest ->
                                    val selected = currentDestination == dest
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.shortLabel
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.shortLabel,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("bottom_nav_${dest.route}")
                                    )
                                }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideScreen) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            AppDestination.entries
                                .filter { it.showInBottomBar }
                                .forEach { dest ->
                                    val selected = currentDestination == dest
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.shortLabel
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.shortLabel,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (cloudSyncState.isCheckingBackup || cloudSyncState.isSyncing) {
                            androidx.compose.material3.LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cloud_sync_progress_bar")
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.TopCenter
                        ) {
                        NavHost(
                            navController = navController,
                            startDestination = AppDestination.BERANDA.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 960.dp)
                        ) {
                            composable(AppDestination.BERANDA.route) {
                                HomeScreen(
                                    settings = settings,
                                    dashboard = dashboard,
                                    isConnected = isConnected,
                                    onNavigate = { navigateTo(it) },
                                    onOpenSession = { session ->
                                        viewModel.openExistingSession(
                                            session.classId,
                                            session.teacherSubjectId,
                                            session.date,
                                            session.session
                                        )
                                        navigateTo(AppDestination.ABSENSI)
                                    }
                                )
                            }
                            composable(AppDestination.ABSENSI.route) {
                                AttendanceScreen(
                                    classes = classes,
                                    students = students,
                                    teacherSubjects = teacherSubjects,
                                    state = attendanceState,
                                    onEnsureDefaults = { viewModel.ensureAttendanceDefaults() },
                                    onSelectClass = { viewModel.selectAttendanceClass(it) },
                                    onSelectTeacherSubject = { viewModel.selectAttendanceTeacherSubject(it) },
                                    onSelectDate = { viewModel.selectAttendanceDate(it) },
                                    onSetStudentStatus = { sid, st -> viewModel.setStudentStatus(sid, st) },
                                    onSetStudentNote = { sid, note -> viewModel.setStudentNote(sid, note) },
                                    onMarkAllPresent = { viewModel.markAllPresent() },
                                    onSaveAttendance = { viewModel.saveCurrentAttendance() },
                                    onGoToClasses = { navigateTo(AppDestination.KELAS) },
                                    onGoToTeachers = { navigateTo(AppDestination.GURU_MAPEL) },
                                    isBusy = isBusy,
                                    pendingImportPreview = pendingAttendanceImport,
                                    onExportTemplate = { uri -> viewModel.exportAttendanceTemplate(context, uri) },
                                    onImportTemplateUri = { uri -> viewModel.inspectAttendanceTemplate(context, uri) },
                                    onConfirmImport = { viewModel.confirmAttendanceImport() },
                                    onDismissImport = { viewModel.dismissAttendanceImport() }
                                )
                            }
                            composable(AppDestination.PENILAIAN.route) {
                                val savedGradeSessions = remember(gradeDetails) {
                                    MainViewModel.buildGradeSessionSummaries(gradeDetails)
                                }
                                GradeScreen(
                                    classes = classes,
                                    students = students,
                                    teacherSubjects = teacherSubjects,
                                    state = gradeState,
                                    onEnsureDefaults = { viewModel.ensureGradeDefaults() },
                                    onSelectClass = { viewModel.selectGradeClass(it) },
                                    onSelectTeacherSubject = { viewModel.selectGradeTeacherSubject(it) },
                                    onSelectType = { viewModel.selectGradeType(it) },
                                    onSelectTitle = { viewModel.selectGradeTitle(it) },
                                    onSelectDate = { viewModel.selectGradeDate(it) },
                                    onSetStudentScore = { sid, txt -> viewModel.setStudentScore(sid, txt) },
                                    onSetStudentNote = { sid, note -> viewModel.setStudentGradeNote(sid, note) },
                                    onFillAllEmpty = { viewModel.fillAllEmptyGrades(it) },
                                    onSaveGrades = { viewModel.saveCurrentGrades() },
                                    onGoToClasses = { navigateTo(AppDestination.KELAS) },
                                    onGoToTeachers = { navigateTo(AppDestination.GURU_MAPEL) },
                                    savedSessions = savedGradeSessions,
                                    onOpenSavedSession = { viewModel.openExistingGradeSession(it) },
                                    onUpdateSessionMetadata = { orig, type, title, date ->
                                        viewModel.updateGradeSessionMetadata(orig, type, title, date)
                                    },
                                    onDeleteSavedSession = { viewModel.deleteGradeSession(it) },
                                    onCancelEdit = { viewModel.cancelEditingGradeSession() },
                                    gradePresets = settings.gradePresets,
                                    classTemplateCounts = settings.classTemplateCounts,
                                    allGradeDetails = gradeDetails,
                                    onAddGradePreset = { type, name -> viewModel.addGradePreset(type, name) },
                                    onRenameGradePreset = { type, oldName, newName ->
                                        viewModel.renameGradePreset(type, oldName, newName)
                                    },
                                    onDeleteGradePreset = { type, name -> viewModel.deleteGradePreset(type, name) },
                                    onResetGradePresets = { type -> viewModel.resetGradePresets(type) },
                                    isBusy = isBusy,
                                    pendingImportPreview = pendingGradeImport,
                                    onExportTemplate = { uri, asExcel, counts ->
                                        viewModel.exportGradeTemplate(context, uri, asExcel, counts)
                                    },
                                    onImportTemplateUri = { uri -> viewModel.inspectGradeTemplate(context, uri) },
                                    onConfirmImport = { viewModel.confirmGradeImport() },
                                    onDismissImport = { viewModel.dismissGradeImport() }
                                )
                            }
                            composable(AppDestination.REKAP.route) {
                                ReportScreen(
                                    settings = settings,
                                    classes = classes,
                                    students = students,
                                    teacherSubjects = teacherSubjects,
                                    allDetails = attendanceDetails,
                                    gradeDetails = gradeDetails,
                                    isBusy = isBusy,
                                    onExportPdf = { uri, payload ->
                                        viewModel.exportReportPdf(context, uri, payload)
                                    },
                                    onExportExcel = { uri, payload ->
                                        viewModel.exportReportExcel(context, uri, payload)
                                    },
                                    onExportGradePdf = { uri, payload ->
                                        viewModel.exportGradeReportPdf(context, uri, payload)
                                    },
                                    onExportGradeExcel = { uri, payload ->
                                        viewModel.exportGradeReportExcel(context, uri, payload)
                                    },
                                    onOpenSession = { session ->
                                        viewModel.openExistingSession(
                                            session.classId,
                                            session.teacherSubjectId,
                                            session.date,
                                            session.session
                                        )
                                        navigateTo(AppDestination.ABSENSI)
                                    },
                                    onDeleteSession = { viewModel.deleteSession(it) },
                                    onOpenGradeSession = { session ->
                                        viewModel.openExistingGradeSession(session)
                                        navigateTo(AppDestination.PENILAIAN)
                                    },
                                    onUpdateGradeSessionMeta = { orig, type, title, date ->
                                        viewModel.updateGradeSessionMetadata(orig, type, title, date)
                                    },
                                    onDeleteGradeSession = { viewModel.deleteGradeSession(it) }
                                )
                            }
                            composable(AppDestination.KELAS.route) {
                                ClassScreen(
                                    classes = classes,
                                    students = students,
                                    onAddClass = { n, g, m, h -> viewModel.addClass(n, g, m, h) },
                                    onUpdateClass = { viewModel.updateClass(it) },
                                    onDeleteClass = { viewModel.deleteClass(it) }
                                )
                            }
                            composable(AppDestination.SISWA.route) {
                                StudentScreen(
                                    classes = classes,
                                    students = students,
                                    onAddStudent = { nisn, name, gender, cid ->
                                        viewModel.addStudent(nisn, name, gender, cid)
                                    },
                                    onUpdateStudent = { viewModel.updateStudent(it) },
                                    onDeleteStudent = { viewModel.deleteStudent(it) },
                                    onDeleteAllStudents = { viewModel.deleteAllStudents() },
                                    onDeleteStudentsByClass = { cid, name -> viewModel.deleteStudentsByClass(cid, name) },
                                    onGoToClasses = { navigateTo(AppDestination.KELAS) },
                                    pendingImportPreview = pendingStudentImport,
                                    onExportStudentTemplate = { uri, includeExisting, asExcel ->
                                        viewModel.exportStudentTemplate(context, uri, includeExisting, asExcel)
                                    },
                                    onImportStudentTemplateUri = { uri ->
                                        viewModel.inspectStudentTemplate(context, uri)
                                    },
                                    onConfirmStudentImport = { viewModel.confirmStudentImport() },
                                    onDismissStudentImport = { viewModel.dismissStudentImport() }
                                )
                            }
                            composable(AppDestination.GURU_MAPEL.route) {
                                TeacherSubjectScreen(
                                    teacherSubjects = teacherSubjects,
                                    onAdd = { t, s, nip -> viewModel.addTeacherSubject(t, s, nip) },
                                    onUpdate = { viewModel.updateTeacherSubject(it) },
                                    onDelete = { viewModel.deleteTeacherSubject(it) }
                                )
                            }
                            composable(AppDestination.BACKUP.route) {
                                BackupRestoreScreen(
                                    settings = settings,
                                    dashboard = dashboard,
                                    attendanceRecordCount = attendanceDetails.size,
                                    gradeRecordCount = gradeDetails.size,
                                    isConnected = isConnected,
                                    isBusy = isBusy,
                                    cloudSyncState = cloudSyncState,
                                    pendingPreview = pendingRestorePreview,
                                    onCloudBackup = { viewModel.backupToCloud() },
                                    onCloudRestore = { viewModel.restoreFromCloud() },
                                    onExportBackup = { uri -> viewModel.exportBackup(context, uri) },
                                    onInspectBackupFile = { uri -> viewModel.inspectBackupFile(context, uri) },
                                    onConfirmRestore = { viewModel.confirmRestoreBackup() },
                                    onDismissPreview = { viewModel.dismissRestorePreview() }
                                )
                            }
                            composable(AppDestination.PENGATURAN.route) {
                                SettingsScreen(
                                    settings = settings,
                                    userEmail = cloudSyncState.email,
                                    userDisplayName = cloudSyncState.displayName,
                                    onSignOut = onSignOut,
                                    onPickProfilePhoto = { uri -> viewModel.updateProfilePhoto(context, uri) },
                                    onRemoveProfilePhoto = { viewModel.removeProfilePhoto(context) },
                                    onSaveProfile = { t, nip, s, y -> viewModel.saveProfileSettings(t, nip, s, y) },
                                    onSelectThemeMode = { viewModel.setThemeMode(it) },
                                    onSeedSampleData = { viewModel.seedSampleData() },
                                    onClearAllData = { viewModel.clearAllDatabaseData() }
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            icon = {
                Icon(
                    imageVector = AppDestination.exitIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Keluar dari e-Smapa?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Seluruh data yang telah Anda simpan aman di database perangkat. Apakah Anda ingin menutup aplikasi?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitDialog = false
                        (context as? Activity)?.finishAffinity()
                    },
                    modifier = Modifier.testTag("confirm_exit_button")
                ) {
                    Text("Keluar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Keluar dari Akun Google?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "Sebelum keluar dari ${cloudSyncState.email}, seluruh data siswa, kelas, absensi, nilai, dan profil Anda akan otomatis disimpan ke Cloud agar langsung terisi saat login lagi di HP lain.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text("Keluar Akun")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showAutoRestorePrompt) {
        val remote = cloudSyncState.profile
        AlertDialog(
            onDismissRequest = { viewModel.dismissAutoRestorePrompt() },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Backup Cloud Ditemukan", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = if (remote != null) {
                        "Ditemukan data tersimpan di akun ${cloudSyncState.email} (${remote.classCount} kelas, ${remote.studentCount} siswa, ${remote.attendanceCount} absensi, ${remote.gradeCount} nilai). Pulihkan ke perangkat ini sekarang?"
                    } else {
                        "Ditemukan data tersimpan di cloud untuk akun ${cloudSyncState.email}. Pulihkan ke perangkat ini sekarang?"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.restoreFromCloud() },
                    modifier = Modifier.testTag("confirm_auto_restore_button")
                ) {
                    Text("Pulihkan Sekarang")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissAutoRestorePrompt() }) {
                    Text("Nanti Saja")
                }
            }
        )
    }
}
