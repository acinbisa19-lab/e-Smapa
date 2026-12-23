package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(
    exception: Exception,
    operationType: OperationType,
    path: String?
) {
    val user = Firebase.auth.currentUser
    val payload = runCatching {
        JSONObject().apply {
            put("operationType", operationType.name)
            put("path", path ?: JSONObject.NULL)
            put("error", exception.message ?: exception.javaClass.simpleName)
            put("userId", user?.uid ?: JSONObject.NULL)
            put("email", user?.email ?: JSONObject.NULL)
            put("hasVerifiedEmail", user?.isEmailVerified ?: false)
        }.toString()
    }.getOrDefault("operation=${operationType.name} path=$path error=${exception.message}")

    Log.e("FirestoreError", payload, exception)
}
