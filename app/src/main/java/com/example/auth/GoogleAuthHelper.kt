package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.BuildConfig
import com.example.domain.ArabicNormalizer
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return null
    return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
    onEmailVerificationRequired: (String) -> Unit = {}
) {
    val existing = Firebase.auth.currentUser
    if (existing != null) {
        val emailCheck = ArabicNormalizer.validateAndNormalizeGmail(existing.email.orEmpty())
        if (emailCheck.isFailure) {
            Firebase.auth.signOut()
            onUnauthenticated()
            return
        }
        if (existing.isEmailVerified) {
            onAuthSuccess()
        } else {
            onEmailVerificationRequired(existing.email.orEmpty())
        }
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                    .await()
                val user = authResult.user
                val emailCheck = ArabicNormalizer.validateAndNormalizeGmail(user?.email.orEmpty())
                if (emailCheck.isSuccess && user?.isEmailVerified == true) {
                    onAuthSuccess()
                } else {
                    Firebase.auth.signOut()
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("تعذّر تشغيل تسجيل الدخول بـ Google بدون نافذة نشطة")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("إعدادات Google Sign-In غير مكتملة")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                    .await()
                val user = authResult.user
                val email = user?.email.orEmpty()
                val emailCheck = ArabicNormalizer.validateAndNormalizeGmail(email)
                if (emailCheck.isSuccess && user?.isEmailVerified == true) {
                    onAuthSuccess()
                } else {
                    withContext(NonCancellable) {
                        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                        Firebase.auth.signOut()
                    }
                    onAuthError("يُقبل حساب Gmail الشخصي (@gmail.com) الموثّق حصراً لمنع الحسابات الوهمية")
                }
            } else {
                onAuthError("نوع بيانات الدخول غير مدعوم")
            }
        } catch (e: GetCredentialCancellationException) {
            if (BuildConfig.DEBUG) Log.w("Auth", "Google Sign-In cancelled: ${e.message}")
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e("Auth", "Google Sign-In failed", e)
            onAuthError("تعذّر إتمام تسجيل الدخول بـ Google — تحقّق من الاتصال وحاول مجدداً")
        }
    }
}

fun signInWithGmailPassword(
    rawEmail: String,
    password: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onVerificationRequired: (String) -> Unit,
    onAuthError: (String) -> Unit
) {
    val emailResult = ArabicNormalizer.validateAndNormalizeGmail(rawEmail)
    val email = emailResult.getOrElse {
        onAuthError(it.message ?: "أدخل بريد Gmail صحيحاً (@gmail.com)")
        return
    }
    if (password.length < 6) {
        onAuthError("كلمة المرور يجب أن تتكون من 6 أحرف على الأقل")
        return
    }
    scope.launch {
        try {
            val result = Firebase.auth.signInWithEmailAndPassword(email, password).await()
            val user = result.user
            if (user == null) {
                onAuthError("تعذّر التحقق من بيانات الحساب")
                return@launch
            }
            if (user.isEmailVerified) {
                onAuthSuccess()
            } else {
                onVerificationRequired(email)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthInvalidUserException) {
            onAuthError("لا يوجد حساب مسجّل بهذا البريد الإلكتروني")
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            onAuthError("البريد الإلكتروني أو كلمة المرور غير صحيحة")
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e("Auth", "Email sign-in failed", e)
            onAuthError("تعذّر تسجيل الدخول حالياً — تحقّق من الاتصال وحاول مجدداً")
        }
    }
}

fun signUpWithGmailPassword(
    rawEmail: String,
    password: String,
    confirmPassword: String,
    scope: CoroutineScope,
    onVerificationSent: (String) -> Unit,
    onAuthError: (String) -> Unit
) {
    val emailResult = ArabicNormalizer.validateAndNormalizeGmail(rawEmail)
    val email = emailResult.getOrElse {
        onAuthError(it.message ?: "أدخل بريد Gmail صحيحاً (@gmail.com)")
        return
    }
    if (password.length < 8) {
        onAuthError("يُنصح بكلمة مرور من 8 أحرف أو أكثر لحماية حسابك")
        return
    }
    if (password != confirmPassword) {
        onAuthError("تأكيد كلمة المرور غير مطابق")
        return
    }
    scope.launch {
        try {
            val result = Firebase.auth.createUserWithEmailAndPassword(email, password).await()
            val user = result.user
            if (user != null) {
                runCatching { user.sendEmailVerification().await() }
                onVerificationSent(email)
            } else {
                onAuthError("تعذّر إنشاء الحساب، حاول مجدداً")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthUserCollisionException) {
            onAuthError("هذا البريد مسجّل مسبقاً — جرّب تسجيل الدخول أو استعادة كلمة المرور")
        } catch (_: FirebaseAuthWeakPasswordException) {
            onAuthError("كلمة المرور ضعيفة — استخدم 8 أحرف مع أرقام أو رموز")
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            onAuthError("صيغة البريد الإلكتروني غير صالحة")
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e("Auth", "Email sign-up failed", e)
            onAuthError("تعذّر إنشاء الحساب حالياً — تحقّق من الاتصال وحاول مجدداً")
        }
    }
}

fun resendVerificationEmail(
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser ?: run {
        onError("سجّل دخولك أولاً لإعادة إرسال رسالة التوثيق")
        return
    }
    scope.launch {
        try {
            user.sendEmailVerification().await()
            onSuccess("تم إرسال رسالة توثيق جديدة إلى ${user.email.orEmpty()}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w("Auth", "Resend verification failed: ${e.message}")
            onError("تعذّر إعادة الإرسال الآن — انتظر قليلاً وحاول مجدداً")
        }
    }
}

fun refreshEmailVerificationStatus(
    scope: CoroutineScope,
    onVerified: () -> Unit,
    onStillUnverified: () -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser ?: run {
        onError("انتهت الجلسة، أعد تسجيل الدخول")
        return
    }
    scope.launch {
        try {
            user.reload().await()
            val refreshed = Firebase.auth.currentUser
            if (refreshed?.isEmailVerified == true) {
                refreshed.getIdToken(true).await()
                onVerified()
            } else {
                onStillUnverified()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w("Auth", "Reload verification failed: ${e.message}")
            onError("تعذّر التحقق من حالة البريد الآن — حاول مجدداً")
        }
    }
}

fun sendGmailPasswordReset(
    rawEmail: String,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val emailResult = ArabicNormalizer.validateAndNormalizeGmail(rawEmail)
    val email = emailResult.getOrElse {
        onError(it.message ?: "أدخل بريد Gmail صحيحاً (@gmail.com)")
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(email).await()
            onSuccess("أرسلنا رابط إعادة تعيين كلمة المرور إلى $email (إن كان مسجلاً)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w("Auth", "Password reset failed: ${e.message}")
            onError("تعذّر إرسال رابط الاستعادة حالياً — حاول مجدداً")
        }
    }
}

suspend fun deleteCurrentFirebaseAccount(credentialManager: CredentialManager): AccountDeletionResult {
    val user = Firebase.auth.currentUser ?: return AccountDeletionResult.Deleted
    return try {
        withContext(NonCancellable) {
            user.delete().await()
            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
            Firebase.auth.signOut()
        }
        AccountDeletionResult.Deleted
    } catch (_: FirebaseAuthRecentLoginRequiredException) {
        AccountDeletionResult.RequiresRecentLogin
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (BuildConfig.DEBUG) Log.w("Auth", "Account delete failed: ${e.message}")
        AccountDeletionResult.Failed("تعذّر حذف حساب الدخول حالياً — أعد المحاولة بعد قليل")
    }
}

sealed interface AccountDeletionResult {
    data object Deleted : AccountDeletionResult
    data object RequiresRecentLogin : AccountDeletionResult
    data class Failed(val message: String) : AccountDeletionResult
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }
}
