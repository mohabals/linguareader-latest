package com.example.data.remote.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

data class FirestoreErrorInfo(
    val error: String,
    val code: String,
    val operationType: OperationType,
    val path: String?,
    val uid: String?
)

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
): FirestoreErrorInfo {
    val auth = FirebaseAuth.getInstance()
    val code = (error as? FirebaseFirestoreException)?.code?.name ?: error::class.java.simpleName
    val info = FirestoreErrorInfo(
        error = error.message ?: "Unknown Firestore error",
        code = code,
        operationType = operationType,
        path = path,
        uid = auth.currentUser?.uid
    )
    Log.e("FirestoreError", "Operation=${info.operationType} Path=${info.path} Code=${info.code} Msg=${info.error}")
    return info
}
