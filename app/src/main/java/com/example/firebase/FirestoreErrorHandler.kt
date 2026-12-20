package com.example.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
): Throwable {
    val user = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Throwable) {
        null
    }
    val payload = JSONObject().apply {
        put("error", error.message ?: error.javaClass.simpleName)
        put("operationType", operationType.value)
        put("path", path ?: JSONObject.NULL)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("email", user?.email ?: JSONObject.NULL)
                put("emailVerified", user?.isEmailVerified ?: false)
                val providers = JSONArray()
                user?.providerData?.forEach { info ->
                    providers.put(
                        JSONObject().apply {
                            put("providerId", info.providerId)
                            put("email", info.email ?: JSONObject.NULL)
                        },
                    )
                }
                put("providerInfo", providers)
            },
        )
    }
    Log.e("FirestoreError", payload.toString(), error)
    return error
}
