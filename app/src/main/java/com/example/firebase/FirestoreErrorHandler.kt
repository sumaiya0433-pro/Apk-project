package com.example.firebase

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

enum class FirestoreOperationType {
    GET, LIST, CREATE, UPDATE, DELETE, WRITE
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"
    private val json = Json { prettyPrint = false }

    fun handleFirestoreError(
        error: Throwable,
        operationType: FirestoreOperationType,
        path: String?
    ): IllegalStateException {
        val auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser
        val firestoreException = error as? FirebaseFirestoreException
        val errCode = firestoreException?.code?.name ?: "UNKNOWN"

        val payload = buildJsonObject {
            put("error", error.message ?: error.toString())
            put("code", errCode)
            put("operationType", operationType.name.lowercase())
            put("path", path ?: "")
            put("authInfo", buildJsonObject {
                put("userId", currentUser?.uid ?: "")
                put("email", currentUser?.email ?: "")
                put("emailVerified", currentUser?.isEmailVerified ?: false)
                put("isAnonymous", currentUser?.isAnonymous ?: false)
                put("providerId", currentUser?.providerId ?: "")
            })
        }

        val serialized = json.encodeToString(payload)
        Log.e(TAG, "Firestore Error: $serialized", error)

        val userFriendly = when (firestoreException?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied for ${operationType.name.lowercase()} on ${path ?: "shop data"}. Check owner or staff permissions."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud sync unavailable right now. Changes stay cached offline."
            else -> error.message ?: "Firestore ${operationType.name.lowercase()} failed"
        }

        return IllegalStateException(userFriendly, error)
    }

    fun reportClientErrorBestEffort(
        db: FirebaseFirestore,
        ownerUid: String,
        kind: String,
        error: Throwable
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (ownerUid.isBlank()) return
        val errId = "err_" + UUID.randomUUID().toString().replace("-", "").take(16)
        val payload = hashMapOf<String, Any?>(
            "uid" to uid,
            "ownerUid" to ownerUid,
            "kind" to kind.take(40),
            "message" to (error.message ?: error.toString()).take(3500),
            "stack" to error.stackTraceToString().take(3000),
            "createdAt" to Timestamp.now()
        )
        db.collection("app_errors").document(errId).set(payload)
    }
}
