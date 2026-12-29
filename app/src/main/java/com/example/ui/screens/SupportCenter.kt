package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.auth.AccountVerificationApi
import com.example.auth.verificationMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

private enum class HelpTopic(val label: String, val advice: String) {
    LOGIN("تسجيل الدخول", "تأكد من الاتصال واستعمال Gmail الصحيح. فعّل البريد من الرابط إذا استخدمت كلمة مرور، أو جرّب Google. لا ترسل كلمة المرور أو رمز التحقق."),
    FIREBASE("حفظ الإجابات أو الإعدادات", "جرّب إعادة المحاولة لتجديد الجلسة. إذا استمر رفض الوصول، أرسل نوع الخطأ الظاهر فقط؛ لا تمسح بياناتك قبل مراجعة الدعم."),
    OWNERSHIP("توثيق TikTok", "تأكد من اسم المستخدم لا اسم العرض، ثم اربط الحساب الرسمي أو ضع الرمز المؤقت في النبذة واضغط تحديث حالة التوثيق. لا ترسل الرمز للدعم."),
    CONNECTION("فحص البث والاتصال", "افتح بثًا فعليًا من الحساب الموثق واطلب تعليقًا حقيقيًا. راجع الإنترنت وإذن إشعار البث. عند الانقطاع لا تعتمد نتائج الجولة قبل مراجعتها."),
    MATCHING("المطابقة وترتيب الفائزين", "ضع كل صيغة مقبولة في سطر مستقل. راجع تكافؤ الفواصل والأرقام قبل بدء الجولة. لا تتغير القواعد أثناء الجولة. الترتيب مبني على التعليقات التي وصلت."),
    DISPLAY("العرض والصور", "راجع إعداد صفحة العرض والخصوصية. إذا لم تظهر مشاركة الشاشة فعطّل منع التصوير فقط عند رغبتك في المشاركة. قلّل صور المشاركين عند ضعف الاتصال."),
    PRIVACY("الخصوصية وحذف الحساب", "يمكنك حذف بيانات الحساب من قسم الخصوصية بعد إعادة المصادقة. للإبلاغ عن تسريب لا ترفق بيانات المتضررين أو رموز الدخول."),
    SECURITY("بلاغ أمني أو حقوق ملكية", "صف المشكلة دون نشر أسرار أو صور بيانات الآخرين. اذكر خطوات إعادة ظهور الخطأ بصورة آمنة، أو اسم المادة محل المطالبة."),
    SUGGESTION("اقتراح أو تحسين", "صف ما ترغب بتغييره ولماذا، وكيف تتوقع أن يعمل."),
    OTHER("مشكلة أخرى", "صف الشاشة والخطوة التي حدثت عندها المشكلة، وما توقعت حدوثه وما حدث فعلاً.")
}

@Composable
internal fun SupportCenter(onOpenDeveloper: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf(HelpTopic.LOGIN) }
    var menu by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reference by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    Text("اختر موضوع المساعدة", style = MaterialTheme.typography.titleMedium)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { menu = true }, enabled = !sending, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(topic.label)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            HelpTopic.entries.forEach { item ->
                DropdownMenuItem(text = { Text(item.label) }, onClick = {
                    topic = item; menu = false; error = null; reference = null; copied = false
                })
            }
        }
    }
    Text(topic.advice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    Text("إرسال للمطور", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(value = message, onValueChange = { message = it.take(2000); error = null; reference = null; copied = false },
        modifier = Modifier.fillMaxWidth(), label = { Text("وصف المشكلة أو الاقتراح") }, minLines = 3, maxLines = 7,
        enabled = !sending, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
        supportingText = { Text("${message.length}/2000 — لا ترسل كلمات المرور أو الرموز أو بيانات الآخرين.") })
    Text("يصل البلاغ مع فئته وإصدار التطبيق إلى المطور. لا تُرفق سجلات أو إجابات البث تلقائيًا.", style = MaterialTheme.typography.bodySmall)
    Button(onClick = {
        val submitted = message.trim()
        sending = true; error = null; reference = null
        scope.launch {
            try {
                val data = AccountVerificationApi.call("submitSupportReport", JSONObject()
                    .put("category", topic.name).put("message", submitted).put("version", BuildConfig.VERSION_NAME))
                reference = data.getString("reference")
                message = ""
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = verificationMessage(e) }
            finally { sending = false }
        }
    }, enabled = !sending && message.trim().length >= 10, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        if (sending) CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        else Text("إرسال البلاغ")
    }
    reference?.let { Text("تم استلام البلاغ. الرقم المرجعي: $it", color = MaterialTheme.colorScheme.primary) }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (error != null || message.isNotBlank()) {
        OutlinedButton(onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("ترقّب", "${topic.label}\n${message.trim()}"))
            copied = true
        }, enabled = !sending && message.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text(if (copied) "تم نسخ النص" else "نسخ البلاغ للتواصل عبر TikTok")
        }
    }
    TextButton(onClick = onOpenDeveloper, modifier = Modifier.fillMaxWidth()) { Text("فتح صفحة المبدع على TikTok") }
}
