package com.rulvix.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.rulvix.R

/** Real Google Sign-In through Android Credential Manager (free). Needs the OAuth web client ID. */
object GoogleSignIn {
    sealed class Result {
        data class Success(val email: String, val name: String?, val idToken: String) : Result()
        object Cancelled : Result()
        data class Failed(val message: String) : Result()
    }

    fun isConfigured(context: Context): Boolean = clientId(context).isNotBlank()

    private fun clientId(context: Context): String =
        try {
            context.getString(R.string.google_web_client_id).trim()
        } catch (_: Throwable) {
            ""
        }

    private fun findActivity(context: Context): Activity? {
        var c: Context? = context
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }

    suspend fun signIn(context: Context): Result {
        val activity = findActivity(context) ?: return Result.Failed("No activity")
        return try {
            val option = GetSignInWithGoogleOption.Builder(clientId(context)).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val response = CredentialManager.create(activity).getCredential(context = activity, request = request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                Result.Success(google.id, google.displayName, google.idToken)
            } else {
                Result.Failed("Unexpected credential type")
            }
        } catch (_: GetCredentialCancellationException) {
            Result.Cancelled
        } catch (e: GetCredentialException) {
            Result.Failed(e.message ?: e.javaClass.simpleName)
        } catch (e: Exception) {
            Result.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    /** Forgets the Google session kept by Credential Manager (call on sign out). */
    suspend fun clearState(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Throwable) {
        }
    }
}
