package com.example.ui.screens

import com.example.ui.components.BroadcastBackdrop
import com.example.ui.components.BrandCopper
import com.example.ui.components.BrandIvory
import com.example.ui.components.BrandMuted
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.onGoogleSignInClicked
import com.example.auth.AccountVerificationApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.FirebaseAuth
import com.example.ui.components.AnimatedBrandMark

// The mandatory gate applies also to accounts migrated from earlier versions.
internal const val CONSENT_VERSION = 3
@Composable
fun EntryConsent(onAccepted: () -> Unit) {
    var accepted by remember { mutableStateOf(false) }
    var adult by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf(false) }
    var section by remember { mutableStateOf(0) }
    var legal by remember { mutableStateOf<LegalDocument?>(null) }
    legal?.let { LegalDocumentDialog(it) { legal = null } }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AuthBrandHero("مرحبًا بك في ترقّب", "تهيئة حسابك", 80.dp)
        LinearProgressIndicator(progress = { if (section == 0) .5f else 1f }, modifier = Modifier.fillMaxWidth())
        AnimatedContent(section, transitionSpec = { fadeIn(tween(230)) togetherWith fadeOut(tween(110)) }, label = "consent_transition") { step ->
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (step == 0) {
            Text("اتفاقية الاستخدام والخصوصية", style = MaterialTheme.typography.titleLarge)
            Text("ترقّب أداة لإدارة مسابقات البث. استخدم حسابك فقط، واحترم حقوق المشاركين وسياسات TikTok. يحفظ التطبيق بيانات حسابك وإعداداتك وإجاباتك ونتائج الجولات. يمكنك حذف حسابك وبياناتك من الإعدادات. لا تُظهر شاشة المشاهدين البريد أو الإجابات الخاصة أو مفاتيح الاتصال.")
            LegalDocument.entries.forEach { doc ->
                TextButton(onClick = { legal = doc }, modifier = Modifier.fillMaxWidth()) { Text(doc.title) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(accepted, { accepted = it }); Text("قرأت وأوافق على اتفاقية الاستخدام وسياسة الخصوصية وحقوق الملكية الفكرية")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(adult, { adult = it }); Text("أقر بأن عمري 18 عامًا أو أكثر")
            }
            Button(onClick = { section = 1 }, enabled = accepted && adult, modifier = Modifier.fillMaxWidth()) { Text("متابعة") }
        } else {
            Text("تنبيه مهم", style = MaterialTheme.typography.headlineSmall)
            Text("التطبيق في المرحلة التجريبية. حرصًا على أمانك وخصوصيتك، ننصح باستخدام بريد Gmail ثانوي لا يحتوي على حساباتك أو ملفاتك الشخصية.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(warning, { warning = it }); Text("اطلعت على التنبيه")
            }
            Button(onClick = onAccepted, enabled = warning, modifier = Modifier.fillMaxWidth()) { Text("متابعة إلى التطبيق") }
            TextButton(onClick = { section = 0 }) { Text("رجوع") }
        }
        }
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: (initialTiktokUsername: String) -> Unit,
    onOpenDeveloperTikTok: () -> Unit,
    allowAutomaticSignIn: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { CredentialManager.create(context) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var emailMode by remember { mutableStateOf(false) }
    var passwordMode by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var tikTokJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var email by remember { mutableStateOf("") }
    var challenge by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AuthBrandHero("ترقّب", "أدر مسابقات بثك", 94.dp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            loading = true; error = null
            onGoogleSignInClicked(context, manager, onAuthSuccess = { loading = false; onAuthSuccess("") },
                onAuthError = { loading = false; error = it }, scope = scope, onAuthCancelled = { loading = false })
        }, enabled = !loading, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("google_signin_button"), shape = RoundedCornerShape(4.dp)) {
            Text(if (loading) "جارٍ تسجيل الدخول…" else "الدخول بحساب Google")
        }
        OutlinedButton(onClick = {
            if (tikTokJob?.isActive == true) {
                tikTokJob?.cancel()
                tikTokJob = null
                loading = false
            } else {
                loading = true; error = null
                tikTokJob = scope.launch {
                    try {
                        val begin = AccountVerificationApi.call("beginTikTokLogin", org.json.JSONObject())
                        val url = android.net.Uri.parse(begin.getString("url"))
                        require(url.scheme == "https" && url.host == "www.tiktok.com")
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, url))
                        val result = kotlinx.coroutines.withTimeout(10 * 60 * 1000L) {
                            while (true) {
                                kotlinx.coroutines.delay(2500)
                                val status = AccountVerificationApi.call("pollTikTokLogin", org.json.JSONObject()
                                    .put("state", begin.getString("state")).put("verifier", begin.getString("verifier")))
                                if (!status.optBoolean("pending")) return@withTimeout status
                            }
                            kotlin.error("Unreachable")
                        }
                        val authResult = FirebaseAuth.getInstance().signInWithCustomToken(result.getString("token")).await()
                        if (com.example.auth.isEligibleAccount(authResult.user)) onAuthSuccess(result.getString("handle"))
                        else { FirebaseAuth.getInstance().signOut(); error = "تعذر إثبات هوية TikTok" }
                    } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                        error = "انتهت مهلة تسجيل الدخول. حاول مجدداً."
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { error = com.example.auth.verificationMessage(e) }
                    finally { loading = false }
                }
            }
        }, enabled = !loading || tikTokJob?.isActive == true, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(4.dp)) {
            Text(if (tikTokJob?.isActive == true) "إلغاء تسجيل TikTok" else "تسجيل الدخول بواسطة TikTok")
        }
        OutlinedButton(onClick = { emailMode = !emailMode; passwordMode = false; password = ""; confirmPassword = ""; challenge = ""; code = ""; notice = null; error = null }, enabled = !loading, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(4.dp)) { Text("الدخول برمز Gmail") }
        AnimatedVisibility(emailMode) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(email, { email = it }, singleLine = true, enabled = !loading && challenge.isBlank(), label = { Text("بريد Gmail") }, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email))
            if (challenge.isNotBlank()) OutlinedTextField(code, { code = it.mapNotNull { c -> c.digitToIntOrNull()?.toString() }.joinToString("").take(6) }, singleLine = true, enabled = !loading,
                label = { Text("رمز التحقق") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                loading = true; error = null
                scope.launch {
                    try {
                        if (challenge.isBlank()) {
                            require(com.example.domain.ArabicNormalizer.validateAndNormalizeGmail(email).isSuccess)
                            challenge = AccountVerificationApi.call("requestGmailCode", org.json.JSONObject().put("email", email.trim())).getString("challenge")
                        } else {
                            val token = AccountVerificationApi.call("verifyGmailCode", org.json.JSONObject().put("challenge", challenge).put("code", code)).getString("token")
                            val result = FirebaseAuth.getInstance().signInWithCustomToken(token).await()
                            if (com.example.auth.isEligibleAccount(result.user)) onAuthSuccess("") else {
                                FirebaseAuth.getInstance().signOut()
                                error = "تعذّر اعتماد الحساب. سجّل الدخول باستخدام Gmail موثّق."
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { error = com.example.auth.verificationMessage(e) }
                    finally { loading = false }
                }
            }, enabled = !loading && email.isNotBlank() && (challenge.isBlank() || code.length == 6), modifier = Modifier.fillMaxWidth()) {
                Text(if (challenge.isBlank()) "إرسال الرمز" else "تأكيد الرمز")
            }
            if (challenge.isNotBlank()) TextButton(onClick = { challenge = ""; code = "" }, enabled = !loading) { Text("إعادة طلب الرمز") }
        }
        }
        OutlinedButton(onClick = { passwordMode = !passwordMode; emailMode = false; challenge = ""; code = ""; password = ""; confirmPassword = ""; creating = false; error = null; notice = null },
            enabled = !loading, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(4.dp)) { Text("البريد وكلمة المرور") }
        AnimatedVisibility(passwordMode) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(email, { email = it }, singleLine = true, enabled = !loading,
                    label = { Text("بريد Gmail") }, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email))
                OutlinedTextField(password, { password = it }, singleLine = true, enabled = !loading,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    label = { Text("كلمة المرور") }, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
                if (creating) OutlinedTextField(confirmPassword, { confirmPassword = it }, singleLine = true, enabled = !loading,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    label = { Text("تأكيد كلمة المرور") }, modifier = Modifier.fillMaxWidth(),
                    isError = confirmPassword.isNotEmpty() && confirmPassword != password,
                    supportingText = { Text(if (confirmPassword.isNotEmpty() && confirmPassword != password) "كلمتا المرور غير متطابقتين" else "ثمانية أحرف على الأقل") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
                Button(onClick = {
                    loading = true; error = null; notice = null
                    scope.launch {
                        val auth = FirebaseAuth.getInstance()
                        try {
                            val exactEmail = email.trim().lowercase()
                            require(com.example.domain.ArabicNormalizer.validateAndNormalizeGmail(exactEmail).isSuccess)
                            // Preserve the exact Firebase address (do not strip Gmail dots or aliases).
                            val result = if (creating) auth.createUserWithEmailAndPassword(exactEmail, password).await()
                                         else auth.signInWithEmailAndPassword(exactEmail, password).await()
                            val user = requireNotNull(result.user)
                            user.reload().await()
                            if (user.isEmailVerified) {
                                user.getIdToken(true).await()
                                onAuthSuccess("")
                            } else {
                                try {
                                    user.sendEmailVerification().await()
                                    notice = "أُرسل رابط تفعيل البريد. افتحه ثم سجّل الدخول مجدداً."
                                } finally { auth.signOut() }
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) {
                            if (!com.example.auth.isEligibleAccount(auth.currentUser)) auth.signOut()
                            error = when ((e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode) {
                                "ERROR_OPERATION_NOT_ALLOWED" -> "تسجيل البريد وكلمة المرور غير مفعّل في Firebase."
                                "ERROR_EMAIL_ALREADY_IN_USE" -> "البريد مسجل مسبقاً. استخدم الدخول أو استعادة كلمة المرور."
                                "ERROR_WEAK_PASSWORD" -> "اختر كلمة مرور أقوى."
                                "ERROR_TOO_MANY_REQUESTS" -> "محاولات كثيرة. انتظر ثم حاول مجددًا."
                                else -> "تعذّر الدخول. تحقق من بريد Gmail وكلمة المرور والاتصال."
                            }
                        } finally { password = ""; confirmPassword = ""; loading = false }
                    }
                }, enabled = !loading && com.example.domain.ArabicNormalizer.validateAndNormalizeGmail(email).isSuccess &&
                    password.length >= (if (creating) 8 else 1) && (!creating || password == confirmPassword), modifier = Modifier.fillMaxWidth()) {
                    Text(if (creating) "إنشاء حساب وتفعيل البريد" else "تسجيل الدخول")
                }
                TextButton(onClick = { creating = !creating; password = ""; confirmPassword = ""; error = null; notice = null }, enabled = !loading) {
                    Text(if (creating) "لدي حساب بالفعل" else "إنشاء حساب جديد")
                }
                TextButton(onClick = {
                    scope.launch {
                        loading = true; error = null
                        try {
                            FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim().lowercase()).await()
                            notice = "إذا كان البريد مسجلاً فستصلك رسالة استعادة كلمة المرور."
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: Exception) { error = "تعذّر إرسال رسالة الاستعادة. حاول مجدداً." }
                        finally { loading = false }
                    }
                }, enabled = !loading && com.example.domain.ArabicNormalizer.validateAndNormalizeGmail(email).isSuccess) {
                    Text("نسيت كلمة المرور؟")
                }
            }
        }
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        HorizontalDivider()
        TextButton(onClick = { helpOpen = !helpOpen }, modifier = Modifier.fillMaxWidth()) {
            Text(if (helpOpen) "إخفاء المساعدة" else "مساعدة في تسجيل الدخول")
        }
        AnimatedVisibility(helpOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("جرّب Google إذا تعذر رمز Gmail، وافتح رابط تفعيل البريد إذا سجلت بكلمة مرور. عند تعذّر ربط TikTok، عُد للتطبيق بعد إتمام الموافقة.")
                Text("إذا استمر الخطأ، تواصل عبر صفحة الدعم. لا تشارك كلمة مرورك أو رمزك.")
                OutlinedButton(onClick = onOpenDeveloperTikTok, modifier = Modifier.fillMaxWidth()) { Text("فتح قناة الدعم") }
            }
        }

        AnimatedVisibility(error != null) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
        }
    }
}


@Composable
private fun AuthBrandHero(title: String, subtitle: String, markSize: androidx.compose.ui.unit.Dp) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))) {
        BroadcastBackdrop(Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AnimatedBrandMark(markSize, animate = false)
            Text(title, style = MaterialTheme.typography.displaySmall.copy(fontFamily = com.example.ui.theme.YearOfTheCamelFont), color = BrandIvory,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = BrandMuted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
