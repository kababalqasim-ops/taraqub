package com.example.data.firestore

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

/**
 * Privacy-safe Firestore error logger: never emits raw user email addresses or PII in release builds.
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val code = (rootError as? FirebaseFirestoreException)?.code?.name ?: rootError::class.simpleName
    val jsonString = JSONObject().apply {
        put("code", code)
        put("operationType", operationType.value)
        if (BuildConfig.DEBUG) {
            val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            put("error", rootError.message ?: rootError.toString())
            put("path", path)
            put("hasUser", currentUser != null)
            put("emailVerified", currentUser?.isEmailVerified)
        }
    }.toString()

    if (BuildConfig.DEBUG) {
        Log.e("FirestoreError", "Firestore Error: $jsonString")
    } else {
        Log.w("FirestoreError", "Operation failed: ${operationType.value} ($code)")
    }
    return jsonString
}
