package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.app.isFirebaseConfigured
import com.example.data.model.UserSession
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "WeChaAuth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseUser.toUserSession(): UserSession.SignedIn {
    val cleanName = displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: email?.substringBefore('@')
        ?: "صديقي"
    return UserSession.SignedIn(
        uid = uid,
        displayName = cleanName,
        email = email.orEmpty(),
        photoUrl = photoUrl?.toString()
    )
}

object AuthManager {
    fun currentSession(context: Context): UserSession {
        if (!isFirebaseConfigured(context)) return UserSession.Guest
        return try {
            Firebase.auth.currentUser?.toUserSession() ?: UserSession.Guest
        } catch (_: Exception) {
            UserSession.Guest
        }
    }

    fun registerAuthListener(context: Context, onSessionChanged: (UserSession) -> Unit): () -> Unit {
        if (!isFirebaseConfigured(context)) {
            onSessionChanged(UserSession.Guest)
            return {}
        }
        return try {
            val auth = Firebase.auth
            val listener = FirebaseAuth.AuthStateListener { fa ->
                onSessionChanged(fa.currentUser?.toUserSession() ?: UserSession.Guest)
            }
            auth.addAuthStateListener(listener)
            onSessionChanged(auth.currentUser?.toUserSession() ?: UserSession.Guest)
            val remove: () -> Unit = { auth.removeAuthStateListener(listener) }
            remove
        } catch (e: Exception) {
            Log.w(TAG, "Auth listener unavailable: ${e.message}")
            onSessionChanged(UserSession.Guest)
            val noop: () -> Unit = {}
            noop
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        scope: CoroutineScope,
        onAuthSuccess: (UserSession.SignedIn) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        if (!isFirebaseConfigured(context)) {
            onAuthError("خدمة Google Sign-In غير مهيّأة في هذه النسخة (ملف google-services.json غير موجود).")
            return
        }
        val activity = context.findActivity() ?: run {
            onAuthError("تعذر فتح نافذة تسجيل الدخول بحساب Google.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("إعداد Google Sign-In غير مكتمل (default_web_client_id غير موجود).")
            return
        }
        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        .await()
                    val user = result.user
                    if (user != null) {
                        onAuthSuccess(user.toUserSession())
                    } else {
                        onAuthError("لم يتم استلام بيانات الحساب من Google.")
                    }
                } else {
                    onAuthError("نوع بيانات الاعتماد غير مدعوم.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: NoCredentialException) {
                Log.w(TAG, "No Google credential available: ${e.message}", e)
                onAuthError("لم يتم العثور على حساب Google جاهز على هذا الجهاز. أضف حساب Google من إعدادات الهاتف ثم أعد المحاولة.")
            } catch (e: GetCredentialProviderConfigurationException) {
                Log.e(TAG, "Credential provider unavailable: ${e.message}", e)
                onAuthError("خدمات Google Play غير متوفرة أو تحتاج إلى تحديث لتسجيل الدخول.")
            } catch (e: GetCredentialException) {
                Log.e(TAG, "CredentialManager error: ${e.type} - ${e.message}", e)
                onAuthError("تعذر تسجيل الدخول بحساب Google. تأكد أن النسخة موقعة بمفتاح SHA-1 المسجل في Firebase وأن خدمات Google Play محدثة.")
            } catch (e: FirebaseAuthException) {
                Log.e(TAG, "Firebase Auth error: ${e.errorCode} - ${e.message}", e)
                onAuthError("تعذر تأكيد حساب Google مع Firebase (${e.errorCode}). تحقق من تفعيل Google Sign-In وبصمة SHA-1.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "تعذر تسجيل الدخول بحساب Google. حاول مرة أخرى.")
            }
        }
    }

    fun signOut(
        context: Context,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        val credentialManager = CredentialManager.create(context)
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    try {
                        if (isFirebaseConfigured(context)) {
                            Firebase.auth.signOut()
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Sign out warning: ${e.message}")
                    }
                    onSignOutComplete()
                }
            }
        }
    }
}
