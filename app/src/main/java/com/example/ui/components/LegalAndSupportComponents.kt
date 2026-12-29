package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.SupportCategory

enum class LegalDocumentType(val title: String, val sections: List<Pair<String, String>>) {
    TERMS(
        title = "اتفاقية الاستخدام",
        sections = listOf(
            "الأهلية والاستخدام المسموح" to "تطبيق «ترقّب» مخصص لصناع المحتوى البالغين (18 عاماً فأكثر) لإدارة مسابقات البث المباشر بأمان وترتيب عادل للمشاركين.",
            "مسؤولية المبدع" to "يتحمل المبدع كامل المسؤولية عن محتوى أسئلته وجوائزه والتزامه بقوانين بلده وسياسات منصات البث المباشر. لا يضمن التطبيق استمرارية اتصال الخوادم الوسيطة.",
            "حسابات Google وGmail" to "يعتمد الدخول على حساب Google أو بريد Gmail موثّق فقط لمنع الحسابات الوهمية وحماية طابور الإجابات الخاص بكل مستخدم.",
            "الاستقلالية" to "تطبيق ترقّب أداة مستقلة من تطوير ربيع العراقي — العراق، وغير تابع أو مدعوم رسمياً من منصة TikTok."
        )
    ),
    PRIVACY(
        title = "سياسة الخصوصية",
        sections = listOf(
            "البيانات التي نعالجها" to "نعالج بريد Gmail ومعرّف الحساب في Firebase Auth، وقائمة الإجابات الخاصة بك، وملخص آخر 30 دقيقة من أسئلة السجل (دون حفظ نصوص الإجابات في السجل).",
            "التخزين المحلي المشفّر" to "تُحفظ إعدادات المظهر، شعار البث، خلفية شاشة العرض، وأي مفتاح اتصال مخصّص محلياً على جهازك باستخدام تشفير Android Keystore (AES-256-GCM).",
            "مشاركة البيانات وحذفها" to "لا نبيع بياناتك لأي جهة إعلانية. يمكنك حذف جميع بياناتك السحابية والمحلية وحسابك نهائياً من الإعدادات في أي وقت.",
            "حماية البث" to "شاشة العرض للجمهور تفصل الإجابات الخاصة وبيانات الحساب عن المحتوى المعروض للمشاهدين."
        )
    ),
    RIGHTS(
        title = "الملكية الفكرية",
        sections = listOf(
            "الهوية والعلامة التجارية" to "اسم «ترقّب» وشعار الملوية وتصميم غرفة التحكم «نهر دجلة» حقوق محفوظة للمطور ربيع العراقي — العراق.",
            "محتوى المستخدم" to "تبقى ملكية أسئلة وإجابات المسابقات لصاحب الحساب، ويُمنح التطبيق حق معالجتها تقنياً فقط لتشغيل المطابقة أثناء البث.",
            "إشعارات الطرف الثالث" to "جميع أسماء المنصات الخارجية المذكورة تعود لمالكيها وتُذكر فقط لوصف التوافق التقني."
        )
    )
}

@Composable
fun LegalDocumentDialog(
    documentType: LegalDocumentType,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = documentType.title,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                documentType.sections.forEachIndexed { idx, (heading, body) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    if (idx < documentType.sections.lastIndex) {
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = colors.primary, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportCenterSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmitReport: (category: SupportCategory, message: String, onSuccess: (String) -> Unit) -> Unit,
    onOpenDeveloperTikTok: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var selectedCategory by rememberSaveable { mutableStateOf(SupportCategory.BUG) }
    var messageDraft by rememberSaveable { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var submittedRef by rememberSaveable { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = null,
                        tint = colors.primary
                    )
                    Text(
                        text = "مركز الدعم والتواصل",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = colors.onSurfaceVariant)
                }
            }

            if (submittedRef != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "تم استلام بلاغك بنجاح",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "رقم المرجع: $submittedRef",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onPrimaryContainer
                        )
                        Text(
                            text = "لا ترسل كلمات المرور أو رموز التحقق في أي رسالة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("حسناً")
                }
            } else {
                Text(
                    text = "اختر تصنيف الرسالة واكتب تفاصيل المشكلة أو الاقتراح دون مشاركة كلمة المرور أو أي مفتاح سري.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SupportCategory.entries.chunked(3).forEach { rowCategories ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowCategories.forEach { category ->
                                val selected = category == selectedCategory
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clickable { selectedCategory = category },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) colors.primary else colors.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) colors.primary else colors.outlineVariant
                                    )
                                ) {
                                    Text(
                                        text = category.label,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 12.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                            repeat(3 - rowCategories.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = messageDraft,
                    onValueChange = {
                        messageDraft = it.take(2000)
                        validationError = null
                    },
                    label = { Text("تفاصيل البلاغ أو الاقتراح") },
                    placeholder = { Text("اكتب وصفاً واضحاً للمشكلة (10 أحرف على الأقل)...") },
                    isError = validationError != null,
                    supportingText = validationError?.let { msg -> { Text(msg) } },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outline,
                        focusedLabelColor = colors.primary
                    )
                )

                Button(
                    onClick = {
                        val trimmed = messageDraft.trim()
                        if (trimmed.length < 10) {
                            validationError = "اكتب 10 أحرف على الأقل لتوضيح البلاغ"
                        } else {
                            onSubmitReport(selectedCategory, trimmed) { ref ->
                                submittedRef = ref
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary
                        )
                    } else {
                        Text("إرسال البلاغ")
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                OutlinedButton(
                    onClick = onOpenDeveloperTikTok,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("التواصل المباشر عبر صفحة المطور")
                }
            }
        }
    }
}
