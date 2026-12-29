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
import com.example.R
import com.example.domain.ArabicNormalizer
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun isTikTokAccount(user: FirebaseUser?): Boolean =
    user != null && user.uid.matches(Regex("tt_[a-f0-9]{64}")) && user.email.isNullOrBlank()

fun isEligibleAccount(user: FirebaseUser?): Boolean = user != null &&
    ((user.isEmailVerified && ArabicNormalizer.validateAndNormalizeGmail(user.email.orEmpty()).isSuccess) ||
        isTikTokAccount(user))

suspend fun reauthenticateForDeletion(context: Context, manager: CredentialManager, user: FirebaseUser) {
    check(Firebase.auth.currentUser?.uid == user.uid && isEligibleAccount(user))
    val recent = user.getIdToken(true).await().authTimestamp
    if (System.currentTimeMillis() / 1000L - recent in 0..300L) return
    check(!isTikTokAccount(user)) { "سجّل الخروج ثم الدخول عبر TikTok قبل حذف الحساب" }
    val activity = requireNotNull(context.findActivity())
    val request = GetCredentialRequest.Builder().addCredentialOption(
        GetSignInWithGoogleOption.Builder(serverClientId = context.getString(R.string.default_web_client_id)).build()
    ).build()
    val credential = manager.getCredential(activity, request).credential
    check(credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
    val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
    check(Firebase.auth.currentUser?.uid == user.uid)
    user.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
    check(Firebase.auth.currentUser?.uid == user.uid && isEligibleAccount(user))
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val existing = Firebase.auth.currentUser
    if (existing != null) {
        if (isEligibleAccount(existing)) {
            onAuthSuccess()
        } else {
            Firebase.auth.signOut()
            onUnauthenticated()
        }
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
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
                if (isEligibleAccount(authResult.user)) {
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
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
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
                if (isEligibleAccount(authResult.user)) {
                    onAuthSuccess()
                } else {
                    // Enforce strict @gmail.com policy server-verified after Google Sign-In
                    withContext(NonCancellable) {
                        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                        Firebase.auth.signOut()
                    }
                    onAuthError("يُقبل حساب Gmail الشخصي (@gmail.com) حصراً لمنع الحسابات الوهمية")
                }
            } else {
                onAuthError("نوع بيانات الدخول غير مدعوم")
            }
        } catch (e: GetCredentialCancellationException) {
            if (BuildConfig.DEBUG) Log.w("Auth", "Google Sign-In cancelled")
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w("Auth", "Google Sign-In failed")
            onAuthError("تعذّر إتمام تسجيل الدخول بـ Google — تحقّق من الاتصال وحاول مجدداً")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    Firebase.auth.signOut()
    scope.launch(start = CoroutineStart.UNDISPATCHED) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w("Auth", "Failed to clear credential state")
            } finally {
                onComplete()
            }
        }
    }
}


internal class VerificationServiceException(message: String) : IllegalStateException(message)

internal fun verificationMessage(error: Throwable): String = when (error) {
    is VerificationServiceException -> error.message.orEmpty()
    is com.google.firebase.firestore.FirebaseFirestoreException -> when (error.code) {
        com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED -> "تعذّر قراءة إثبات الملكية. تأكد من التوثيق وتفعيل قواعد Firebase."
        else -> "تعذّر قراءة إثبات الملكية. حاول مجدداً."
    }
    else -> "تعذّر الاتصال بخدمة التحقق. حاول مجدداً."
}

// Callable protocol keeps service credentials server-side. App Check is sent for every request.
internal object AccountVerificationApi {
    private val http = okhttp3.OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS).build()

    suspend fun call(name: String, data: org.json.JSONObject): org.json.JSONObject {
        require(name in setOf("requestGmailCode", "verifyGmailCode", "beginTikTokOAuth", "beginBioProof", "verifyBioProof", "beginTikTokLogin", "pollTikTokLogin", "deleteAccountProofs", "getRelayTickets", "submitSupportReport"))
        val project = com.google.firebase.FirebaseApp.getInstance().options.projectId
        require(!project.isNullOrBlank() && project.matches(Regex("[a-z0-9-]+")))
        val appCheck = try {
            com.google.firebase.appcheck.FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            throw VerificationServiceException("لم يتم قبول هوية نسخة التطبيق بواسطة Firebase App Check. تواصل مع المطور.")
        }
        val idToken = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
        val type = with(okhttp3.MediaType.Companion) { "application/json".toMediaType() }
        val body = with(okhttp3.RequestBody.Companion) { org.json.JSONObject().put("data", data).toString().toRequestBody(type) }
        val request = okhttp3.Request.Builder()
            .url("https://us-central1-$project.cloudfunctions.net/$name").post(body)
            .header("X-Firebase-AppCheck", appCheck)
        if (idToken != null) request.header("Authorization", "Bearer $idToken")
        return withContext(kotlinx.coroutines.Dispatchers.IO) {
            http.newCall(request.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val result = runCatching { org.json.JSONObject(raw) }.getOrNull()
                val status = result?.optJSONObject("error")?.optString("status").orEmpty()
                val reason = result?.optJSONObject("error")?.optJSONObject("details")?.optString("reason").orEmpty()
                val message = when {
                    reason == "UNVERIFIED_GMAIL_ACCOUNT" -> "يوجد حساب Gmail غير موثّق بهذا البريد. لحماية حسابك، أعد تعيين كلمة المرور من خيار نسيتها، وأكمل تأكيد البريد قبل المحاولة مجدداً."
                    response.code == 404 -> "خدمة التحقق لم تُنشر بعد."
                    response.code == 401 || response.code == 403 -> "رفضت الخدمة هوية التطبيق أو جلسة الحساب."
                    response.code == 429 -> "محاولات كثيرة، انتظر قليلاً."
                    status == "INVALID_ARGUMENT" -> "راجع اسم حساب TikTok أو بيانات التحقق."
                    status == "FAILED_PRECONDITION" || response.code == 412 -> "لم يكتمل التحقق؛ راجع الرمز أو حالة خدمة التحقق."
                    status == "UNAVAILABLE" || response.code == 503 -> "خدمة التحقق غير متاحة مؤقتاً."
                    !response.isSuccessful || result == null || result.has("error") -> "تعذر الطلب (HTTP ${response.code}). تواصل مع المطور."
                    else -> null
                }
                if (message != null) throw VerificationServiceException(message)
                requireNotNull(result)
                result.getJSONObject("result")
            }
        }
    }
}
