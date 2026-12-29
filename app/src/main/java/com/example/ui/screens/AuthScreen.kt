package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.refreshEmailVerificationStatus
import com.example.auth.resendVerificationEmail
import com.example.auth.sendGmailPasswordReset
import com.example.auth.signInWithGmailPassword
import com.example.auth.signOutUser
import com.example.auth.signUpWithGmailPassword
import com.example.domain.ArabicNormalizer
import com.example.ui.components.DeveloperAttributionFooter
import com.example.ui.components.TaraqqubTactileButton
import com.example.ui.theme.CamelGold
import com.example.ui.theme.LogoRibbonStageBackdrop
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.PalmEmeraldLight
import com.example.ui.theme.stageBottomArcShape

private enum class AuthFormMode { GOOGLE, EMAIL_SIGN_IN, EMAIL_SIGN_UP }

@Composable
fun AuthScreen(
    onAuthSuccess: (initialTiktokUsername: String) -> Unit,
    onOpenDeveloperTikTok: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val colors = MaterialTheme.colorScheme

    var tiktokUsername by remember { mutableStateOf("") }
    var authMode by remember { mutableStateOf(AuthFormMode.GOOGLE) }
    var gmailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var pendingVerificationEmail by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmailInput by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { onAuthSuccess(tiktokUsername) },
            onUnauthenticated = {},
            scope = scope,
            onEmailVerificationRequired = { email ->
                pendingVerificationEmail = email
            }
        )
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.outline,
        focusedLabelColor = colors.primary,
        unfocusedLabelColor = colors.onSurfaceVariant,
        cursorColor = colors.primary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Signature Midnight Tigris Lapis Hero Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(stageBottomArcShape(32.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(PalmEmerald, Color(0xFF10243E), PalmEmeraldLight.copy(alpha = 0.92f))
                    )
                )
        ) {
            LogoRibbonStageBackdrop(
                accentColor = CamelGold,
                lineColor = OnEmerald,
                modifier = Modifier.matchParentSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 28.dp, bottom = 58.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .shadow(20.dp, RoundedCornerShape(28.dp), ambientColor = CamelGold.copy(alpha = 0.45f), spotColor = CamelGold.copy(alpha = 0.4f))
                        .clip(RoundedCornerShape(28.dp))
                        .border(2.dp, CamelGold.copy(alpha = 0.72f), RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.taraqqub_icon_fg),
                        contentDescription = "شعار تطبيق ترقّب",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "ترقّب",
                        style = MaterialTheme.typography.displayLarge,
                        color = OnEmerald
                    )
                    Text(
                        text = "منصة مسابقات تيك توك لايف بأقصى سرعة وأعلى حماية للبث",
                        style = MaterialTheme.typography.bodyLarge,
                        color = OnEmerald.copy(alpha = 0.80f),
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StageFeaturePill(Icons.Filled.Bolt, "رصد لحظي", Modifier.weight(1f))
                    StageFeaturePill(Icons.Filled.Lock, "عزل الشاشة", Modifier.weight(1f))
                    StageFeaturePill(Icons.Filled.Shield, "توثيق Gmail", Modifier.weight(1f))
                }
            }
        }

        // Overlapping Floating Sign-in Card
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .offset(y = (-28).dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                shadowElevation = 10.dp
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 6.dp, height = 22.dp)
                                .clip(CircleShape)
                                .background(CamelGold)
                        )
                        Text(
                            text = if (pendingVerificationEmail != null) {
                                "توثيق بريد Gmail"
                            } else {
                                "تسجيل الدخول وبدء البث"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.onSurface
                        )
                    }

                    if (pendingVerificationEmail != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = colors.primary)
                                    Text(
                                        text = "بانتظار تفعيل بريدك",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                }
                                Text(
                                    text = "افتح الرسالة المرسلة إلى ${pendingVerificationEmail.orEmpty()} واضغط رابط التوثيق ثم عد واضغط زر التحقق.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        TaraqqubTactileButton(
                            text = if (isLoading) "جارٍ التحقق..." else "تحققت من البريد",
                            enabled = !isLoading,
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                isLoading = true
                                refreshEmailVerificationStatus(
                                    scope = scope,
                                    onVerified = {
                                        isLoading = false
                                        pendingVerificationEmail = null
                                        val clean = ArabicNormalizer.sanitizeTikTokUsername(tiktokUsername)
                                        onAuthSuccess(clean)
                                    },
                                    onStillUnverified = {
                                        isLoading = false
                                        errorMessage = "لم يُوثّق البريد بعد — افتح الرسالة في بريدك واضغط الرابط ثم حاول مجدداً"
                                    },
                                    onError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    }
                                )
                            },
                            leadingIcon = Icons.Filled.VerifiedUser,
                            containerColor = PalmEmerald,
                            contentColor = OnEmerald,
                            modifier = Modifier.testTag("verify_email_refresh_button")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                enabled = !isLoading,
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    isLoading = true
                                    resendVerificationEmail(
                                        scope = scope,
                                        onSuccess = { msg ->
                                            isLoading = false
                                            infoMessage = msg
                                        },
                                        onError = { msg ->
                                            isLoading = false
                                            errorMessage = msg
                                        }
                                    )
                                }
                            ) {
                                Text("إعادة إرسال الرابط")
                            }
                            TextButton(
                                enabled = !isLoading,
                                onClick = {
                                    signOutUser(credentialManager, scope) {
                                        pendingVerificationEmail = null
                                        errorMessage = null
                                        infoMessage = null
                                    }
                                }
                            ) {
                                Text("استخدام حساب آخر", color = colors.onSurfaceVariant)
                            }
                        }
                    } else {
                        // Method Tabs (Google vs Gmail + Password)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceVariant)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AuthTabChip(
                                label = "حساب Google",
                                selected = authMode == AuthFormMode.GOOGLE,
                                onClick = {
                                    authMode = AuthFormMode.GOOGLE
                                    errorMessage = null
                                    infoMessage = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                            AuthTabChip(
                                label = "بريد Gmail",
                                selected = authMode != AuthFormMode.GOOGLE,
                                onClick = {
                                    if (authMode == AuthFormMode.GOOGLE) authMode = AuthFormMode.EMAIL_SIGN_IN
                                    errorMessage = null
                                    infoMessage = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = tiktokUsername,
                            onValueChange = { tiktokUsername = it.take(36) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_tiktok_username_input"),
                            label = { Text("اسم حسابك على تيك توك (اختياري)") },
                            placeholder = {
                                Text(
                                    "rabieealiraqi",
                                    style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr)
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                            leadingIcon = {
                                Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = colors.primary)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )

                        if (authMode == AuthFormMode.GOOGLE) {
                            if (isLoading) {
                                Button(
                                    onClick = {},
                                    enabled = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("google_signin_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        disabledContainerColor = PalmEmerald.copy(alpha = 0.85f),
                                        disabledContentColor = OnEmerald
                                    )
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = OnEmerald,
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            } else {
                                TaraqqubTactileButton(
                                    text = "الدخول بحساب Google",
                                    onClick = {
                                        errorMessage = null
                                        infoMessage = null
                                        isLoading = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                isLoading = false
                                                val clean = ArabicNormalizer.sanitizeTikTokUsername(tiktokUsername)
                                                onAuthSuccess(clean)
                                            },
                                            onAuthError = { msg ->
                                                isLoading = false
                                                errorMessage = msg
                                            },
                                            scope = scope,
                                            onAuthCancelled = { isLoading = false }
                                        )
                                    },
                                    leadingIcon = Icons.Filled.VerifiedUser,
                                    containerColor = PalmEmerald,
                                    contentColor = OnEmerald,
                                    height = 56.dp,
                                    modifier = Modifier.testTag("google_signin_button")
                                )
                            }
                        } else {
                            // Gmail + Password Sign-In / Sign-Up
                            OutlinedTextField(
                                value = gmailInput,
                                onValueChange = { gmailInput = it.take(120) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_gmail_input"),
                                label = { Text("بريد Gmail") },
                                placeholder = {
                                    Text(
                                        "name@gmail.com",
                                        style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr)
                                    )
                                },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = colors.primary) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors
                            )

                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it.take(128) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input"),
                                label = { Text("كلمة المرور") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.primary) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors
                            )

                            if (authMode == AuthFormMode.EMAIL_SIGN_UP) {
                                OutlinedTextField(
                                    value = confirmPasswordInput,
                                    onValueChange = { confirmPasswordInput = it.take(128) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_confirm_password_input"),
                                    label = { Text("تأكيد كلمة المرور") },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.primary) },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors
                                )
                            }

                            TaraqqubTactileButton(
                                text = when {
                                    isLoading -> "جارٍ المعالجة..."
                                    authMode == AuthFormMode.EMAIL_SIGN_UP -> "إنشاء حساب وتوثيق البريد"
                                    else -> "تسجيل الدخول"
                                },
                                enabled = !isLoading,
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    isLoading = true
                                    if (authMode == AuthFormMode.EMAIL_SIGN_UP) {
                                        signUpWithGmailPassword(
                                            rawEmail = gmailInput,
                                            password = passwordInput,
                                            confirmPassword = confirmPasswordInput,
                                            scope = scope,
                                            onVerificationSent = { email ->
                                                isLoading = false
                                                pendingVerificationEmail = email
                                                infoMessage = "تم إرسال رسالة التوثيق إلى $email"
                                            },
                                            onAuthError = { msg ->
                                                isLoading = false
                                                errorMessage = msg
                                            }
                                        )
                                    } else {
                                        signInWithGmailPassword(
                                            rawEmail = gmailInput,
                                            password = passwordInput,
                                            scope = scope,
                                            onAuthSuccess = {
                                                isLoading = false
                                                val clean = ArabicNormalizer.sanitizeTikTokUsername(tiktokUsername)
                                                onAuthSuccess(clean)
                                            },
                                            onVerificationRequired = { email ->
                                                isLoading = false
                                                pendingVerificationEmail = email
                                            },
                                            onAuthError = { msg ->
                                                isLoading = false
                                                errorMessage = msg
                                            }
                                        )
                                    }
                                },
                                containerColor = PalmEmerald,
                                contentColor = OnEmerald,
                                height = 54.dp,
                                modifier = Modifier.testTag("email_auth_submit_button")
                            )

                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        authMode = if (authMode == AuthFormMode.EMAIL_SIGN_IN) {
                                            AuthFormMode.EMAIL_SIGN_UP
                                        } else {
                                            AuthFormMode.EMAIL_SIGN_IN
                                        }
                                        errorMessage = null
                                        infoMessage = null
                                    }
                                ) {
                                    Text(
                                        if (authMode == AuthFormMode.EMAIL_SIGN_IN) "إنشاء حساب جديد" else "لدي حساب بالفعل"
                                    )
                                }

                                if (authMode == AuthFormMode.EMAIL_SIGN_IN) {
                                    TextButton(
                                        onClick = {
                                            resetEmailInput = gmailInput
                                            showResetDialog = true
                                        }
                                    ) {
                                        Text("نسيت كلمة المرور؟", color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    if (infoMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.primaryContainer.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = infoMessage ?: "",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurface
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.errorContainer,
                            border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "حماية الحسابات: يُتحقّق من بريد Gmail (@gmail.com) الشخصي حصراً، وتُعزل بيانات كل مضيف بالكامل.",
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            DeveloperAttributionFooter(onOpenTikTok = onOpenDeveloperTikTok)
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("استعادة كلمة المرور") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "أدخل بريد Gmail المسجّل وسنرسل لك رابط إعادة تعيين كلمة المرور.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = resetEmailInput,
                        onValueChange = { resetEmailInput = it.take(120) },
                        label = { Text("بريد Gmail") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        errorMessage = null
                        infoMessage = null
                        isLoading = true
                        sendGmailPasswordReset(
                            rawEmail = resetEmailInput,
                            scope = scope,
                            onSuccess = { msg ->
                                isLoading = false
                                infoMessage = msg
                            },
                            onError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            }
                        )
                    }
                ) { Text("إرسال الرابط") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun AuthTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.surface else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun StageFeaturePill(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = OnEmerald.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, OnEmerald.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = CamelGold, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = OnEmerald, maxLines = 1)
        }
    }
}
