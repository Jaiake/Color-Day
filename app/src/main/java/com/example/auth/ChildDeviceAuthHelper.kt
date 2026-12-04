package com.example.auth

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Authentication helper for dedicated child devices.
 * Uses Firebase Anonymous Authentication so a child can connect a device via a caregiver-generated
 * pairing code without needing an email address, Google account, or password.
 * Caregivers MUST continue using GoogleAuthHelper (Google Sign-In).
 */
object ChildDeviceAuthHelper {
    private const val TAG = "ChildDeviceAuth"

    fun isChildDeviceUser(user: FirebaseUser?): Boolean =
        user != null && user.isAnonymous

    /**
     * Establishes (or reuses) a persistent anonymous Firebase Auth session for a paired child device.
     * Surfaces an actionable configuration message if Anonymous Auth is not yet enabled in Firebase Console.
     */
    suspend fun ensureAnonymousChildSession(
        auth: FirebaseAuth = Firebase.auth,
    ): Result<FirebaseUser> {
        val existing = auth.currentUser
        if (existing != null && existing.isAnonymous) {
            return Result.success(existing)
        }
        return try {
            if (existing != null && !existing.isAnonymous) {
                auth.signOut()
            }
            val result = auth.signInAnonymously().await()
            val user = result.user
                ?: return Result.failure(IllegalStateException("Could not create child device session."))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            Log.w(TAG, "Anonymous child auth failed: ${e.errorCode} - ${e.message}", e)
            val code = e.errorCode.uppercase()
            val message = when {
                code.contains("OPERATION_NOT_ALLOWED") || code.contains("ADMIN_ONLY_OPERATION") ->
                    "Anonymous sign-in is not enabled yet in Firebase Console. A parent can enable Authentication → Sign-in method → Anonymous to pair child devices."
                code.contains("NETWORK") ->
                    "Please check your internet connection and try pairing again."
                else -> e.localizedMessage ?: "Unable to connect this device right now."
            }
            Result.failure(IllegalStateException(message, e))
        } catch (e: Exception) {
            Log.w(TAG, "Anonymous child auth error", e)
            Result.failure(e)
        }
    }

    suspend fun signOutChildDevice(auth: FirebaseAuth = Firebase.auth) {
        withContext(NonCancellable) {
            try {
                auth.signOut()
            } catch (e: Exception) {
                Log.w(TAG, "Child sign-out warning: ${e.message}")
            }
        }
    }
}
