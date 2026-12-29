package com.example.ui.screens

import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.material3.OutlinedButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firestore.TaraqqubRepository
import com.example.data.model.RoundHistory
import com.example.data.model.RoundMode
import com.example.data.model.UserProfile
import com.example.domain.FastestAnswerStat
import com.example.domain.RoundAnalytics
import com.example.domain.TopAnswererStat
import com.example.ui.components.DeveloperAttributionFooter
import com.example.ui.components.RankNumberBadge
import com.example.ui.components.TaraqqubTactileButton
import com.example.ui.components.formatDeltaSeconds
import com.example.ui.theme.AlabasterCanvas
import com.example.ui.theme.CamelGold
import com.example.ui.theme.CamelGoldDeep
import com.example.ui.theme.CamelGoldSoft
import com.example.ui.theme.DividerSand
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonSoft
import com.example.ui.theme.OchreSoft
import com.example.ui.theme.OchreWarning
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.PalmEmeraldSoft
import com.example.ui.theme.ReadexProFont
import com.example.ui.theme.SandBorder
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.SurfaceIvory
import com.example.ui.theme.UmberSecondary
import kotlinx.coroutines.delay

@Composable
fun HistoryScreen(
    rounds: List<RoundHistory>,
    onDeleteRound: (String) -> Unit,
    syncIssue: String? = null,
    retry: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<RoundHistory?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<RoundHistory?>(null) }
    val csv = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val round = pending
        if (uri != null && round != null) scope.launch {
            notice = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write("\uFEFF".toByteArray())
                        out.write("rank,username,elapsed_ms\n".toByteArray())
                        round.parsedWinners().forEach { winner ->
                            // Prevent spreadsheet formula injection.
                            val safe = winner.username.let { if (it.firstOrNull() in listOf('=', '+', '-', '@')) "'$it" else it }.replace("\"", "\"\"")
                            out.write(("${winner.rank},\"$safe\",${winner.deltaMs}\n").toByteArray(Charsets.UTF_8))
                        }
                    } ?: error("Cannot write")
                    "تم حفظ الملف"
                }.getOrElse { "تعذّر حفظ الملف" }
            }
        }
    }
    val image = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val round = pending
        if (uri != null && round != null) scope.launch {
            notice = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val winners=round.parsedWinners()
                    val bmp=android.graphics.Bitmap.createBitmap(1080, maxOf(720, 230+winners.size*108), android.graphics.Bitmap.Config.ARGB_8888)
                    try {
                        val canvas=android.graphics.Canvas(bmp)
                        canvas.drawColor(0xff101c28.toInt())
                        val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color=0xffefb38b.toInt(); textSize=62f; textAlign=android.graphics.Paint.Align.RIGHT }
                        canvas.drawText("ترقّب",1000f,100f,paint)
                        paint.textSize=36f; paint.color=0xfff7f3e7.toInt()
                        winners.forEachIndexed { i,w ->
                            val y=205f+i*108f
                            val name=com.example.domain.ArabicNormalizer.takeCodePoints(w.username,32)
                            paint.textAlign=android.graphics.Paint.Align.RIGHT
                            canvas.drawText("${w.rank}  $name",1000f,y,paint)
                            paint.textAlign=android.graphics.Paint.Align.LEFT
                            canvas.drawText(com.example.ui.components.formatDeltaSeconds(w.deltaMs),80f,y,paint)
                        }
                        context.contentResolver.openOutputStream(uri)?.use { check(bmp.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)) } ?: error("Cannot write")
                    } finally { bmp.recycle() }
                    "تم حفظ الصورة"
                }.getOrElse { "تعذّر حفظ الصورة" }
            }
        }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while(true) { delay(30000); now=System.currentTimeMillis() } }
    val visible=rounds.filter { (it.createdAt?.toDate()?.time ?: now) >= now - TaraqqubRepository.ROUND_TTL_MS }
    LazyColumn(modifier.fillMaxSize().background(palette.background).statusBarsPadding(), contentPadding=PaddingValues(20.dp), verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { Text("السجل", style=MaterialTheme.typography.headlineMedium); Text("نتائج الجولات الأخيرة", color=palette.onSurfaceVariant) }
        if(syncIssue!=null) item { Text(syncIssue,color=palette.error); TextButton(onClick=retry) { Text("إعادة المحاولة") } }
        if(notice!=null) item { Text(notice.orEmpty(),color=palette.primary) }
        if(visible.isEmpty()) item { Text("لا توجد جولات محفوظة بعد",style=MaterialTheme.typography.bodyLarge) }
        items(visible, key={it.id}) { round ->
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(round.promptLabel.ifBlank { "جولة" },style=MaterialTheme.typography.titleLarge)
                Text("${round.totalParticipants} مشارك",color=palette.onSurfaceVariant)
                round.parsedWinners().forEach { w ->
                    Row(Modifier.fillMaxWidth()) {
                        Text("${w.rank}", modifier=Modifier.padding(end=12.dp))
                        Text(w.username,modifier=Modifier.weight(1f))
                        Text(com.example.ui.components.formatDeltaSeconds(w.deltaMs))
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick={pending=round;csv.launch("taraqub-results.csv")}) {Text("CSV")}
                    TextButton(onClick={pending=round;image.launch("taraqub-results.png")}) {Text("صورة")}
                    TextButton(onClick={deleting=round}) {Text("حذف",color=palette.error)}
                }
                HorizontalDivider()
            }
        }
    }
    deleting?.let { round -> AlertDialog(onDismissRequest={deleting=null}, title={Text("حذف الجولة؟")},
        confirmButton={TextButton(onClick={deleting=null;onDeleteRound(round.id)}){Text("حذف")}}, dismissButton={TextButton(onClick={deleting=null}){Text("إلغاء")}}) }
}

@Composable
private fun TopAnswerersCard(stats: List<TopAnswererStat>) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_top_answerers_card"),
        shape = RoundedCornerShape(4.dp),
        color = SurfaceIvory,
        border = BorderStroke(1.dp, SandBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(CamelGoldSoft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = CamelGoldDeep, modifier = Modifier.size(18.dp))
                }
                Text("أكثر 5 إجابةً", style = MaterialTheme.typography.titleLarge, color = EspressoInk)
            }

            HorizontalDivider(color = DividerSand)

            stats.forEachIndexed { idx, stat ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RankNumberBadge(rank = stat.rank, size = 28.dp)
                    Text(
                        text = "@${stat.username}",
                        style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                        color = EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (stat.rank == 1) CamelGoldSoft else PalmEmeraldSoft
                    ) {
                        Text(
                            text = "${stat.correctCount} إجابة",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (stat.rank == 1) CamelGoldDeep else PalmEmerald,
                            fontFamily = ReadexProFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (idx < stats.lastIndex) {
                    HorizontalDivider(color = DividerSand.copy(alpha = 0.65f))
                }
            }
        }
    }
}

@Composable
private fun FastestAnswersCard(stats: List<FastestAnswerStat>) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_fastest_card"),
        shape = RoundedCornerShape(4.dp),
        color = SurfaceIvory,
        border = BorderStroke(1.dp, SandBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(PalmEmeraldSoft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = PalmEmerald, modifier = Modifier.size(18.dp))
                }
                Text("أسرع 5", style = MaterialTheme.typography.titleLarge, color = EspressoInk)
            }

            HorizontalDivider(color = DividerSand)

            stats.forEachIndexed { idx, stat ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RankNumberBadge(rank = stat.rank, size = 28.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "@${stat.username}",
                            style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                            color = EspressoInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stat.questionLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = SandstoneMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (stat.rank == 1) CamelGoldSoft else PalmEmeraldSoft
                    ) {
                        Text(
                            text = formatDeltaSeconds(stat.deltaMs),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (stat.rank == 1) CamelGoldDeep else PalmEmerald,
                            fontFamily = ReadexProFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (idx < stats.lastIndex) {
                    HorizontalDivider(color = DividerSand.copy(alpha = 0.65f))
                }
            }
        }
    }
}

/**
 * Broadcast-safe Settings Screen:
 * - Visible area contains ONLY shareable display preferences, automatic multi-server status,
 *   and the featured Iraqi developer card with artwork.
 * - ALL personal/sensitive data (email, TikTok handle, relays, API key, sign out, delete data)
 *   is kept strictly hidden inside a collapsed expandable tab by default.
 */
@Composable
fun SettingsScreen(
    profile: UserProfile,
    screenPrivacyEnabled: Boolean,
    isDeletingData: Boolean,
    initialApiKey: String,
    onToggleSetting: (key: String, value: Boolean) -> Unit,
    onToggleScreenPrivacy: (Boolean) -> Unit,
    onSaveConnectionSettings: (tiktokUser: String, wssUrl: String, devUrl: String, apiKey: String) -> Unit,
    onStartCalmSimulation: () -> Unit,
    onStartBurstSimulation: () -> Unit,
    onOpenDeveloperTikTok: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAllData: () -> Unit,
    syncIssue: String? = null,
    retry: () -> Unit = {},
    modifier: Modifier = Modifier,
    developerTools: Boolean = false
) {
    val palette = MaterialTheme.colorScheme
    val appearance = com.example.ui.theme.LocalAppearance.current
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("appearance") }
    var advanced by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var legal by remember { mutableStateOf<LegalDocument?>(null) }
    legal?.let { LegalDocumentDialog(it) { legal = null } }
    var handle by remember(profile.tiktokUsername) { mutableStateOf(profile.tiktokUsername) }
    var bridge by remember(profile.wssBridgeUrl) { mutableStateOf(profile.wssBridgeUrl) }
    var token by remember(initialApiKey) { mutableStateOf(initialApiKey) }
    val select: (String) -> Unit = { key -> expanded = if (expanded == key) "" else key }
    LazyColumn(modifier.fillMaxSize().background(palette.background).statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item("header") {
            Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                com.example.ui.components.AnimatedBrandMark(44.dp, animate = false)
                Text("الإعدادات", style = MaterialTheme.typography.headlineMedium)
            }
        }
        if (syncIssue != null) item("sync") {
            Surface(color = palette.errorContainer, shape = RoundedCornerShape(6.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(syncIssue, color = palette.onErrorContainer)
                    TextButton(onClick = retry) { Text("إعادة المحاولة") }
                }
            }
        }
        item("appearance") {
            SettingsSection("المظهر", appearance.value.label, Icons.Filled.Tune, expanded == "appearance", { select("appearance") }) {
                com.example.ui.theme.AppAppearance.entries.forEach { mode ->
                    val selected = appearance.value == mode
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, onClick = { appearance.change(mode) }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = selected, onClick = null)
                        Text(mode.label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        item("matching") {
            SettingsSection("مطابقة الإجابات", "قواعد قبول الصيغ والرموز", Icons.Filled.CheckCircle, expanded == "matching", { select("matching") }) {
                SettingsLine("مطابقة عربية ذكية", profile.smartArabicMatch, "توحيد الهمزات والتشكيل عند تفعيلها") { onToggleSetting("smartArabicMatch", it) }
                SettingsLine("تكافؤ الأرقام", profile.equivalentDigits, "١٢٣ و 123") { onToggleSetting("equivalentDigits", it) }
                SettingsLine("تكافؤ الفاصلتين", profile.equivalentCommas, "، و ,") { onToggleSetting("equivalentCommas", it) }
                Text("تُثبّت قواعد المطابقة عند بدء الجولة حفاظاً على العدالة.", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
            }
        }
        item("display_privacy") {
            SettingsSection("خصوصية العرض", "الصور، الإجابات والتقاط الشاشة", Icons.Filled.Visibility, expanded == "display_privacy", { select("display_privacy") }) {
                SettingsLine("صور المشاركين", profile.showAvatars, "إيقافها يقلل تحميل الصور في البث") { onToggleSetting("showAvatars", it) }
                SettingsLine("إخفاء الإجابات في الطابور", profile.privacyMaskInQueue) { onToggleSetting("privacyMaskInQueue", it) }
                SettingsLine("منع تصوير الشاشة", screenPrivacyEnabled, "قد يمنع مشاركة شاشة العرض أيضًا", onToggleScreenPrivacy)
                SettingsLine("الانتقال التلقائي للجولة التالية", profile.autoAdvanceQueue) { onToggleSetting("autoAdvanceQueue", it) }
            }
        }
        item("account") {
            SettingsSection("الحساب", profile.email.ifBlank { "حساب TikTok" }, Icons.Filled.AlternateEmail, expanded == "account", { select("account") }) {
                Text(profile.email.ifBlank { "مسجل عبر TikTok" }, color = palette.onSurfaceVariant)
                OutlinedTextField(handle, { handle = it.take(32) }, label = { Text("حساب البث") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("توثيق الملكية وفحص الاتصال من الصفحة الرئيسية.", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "إخفاء إعدادات الوسيط" else "إعدادات الاتصال المتقدمة") }
                AnimatedVisibility(advanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("يمكن إدخال حتى أربعة عناوين WSS موثوقة. يُرسل اسم البث إليها والمفتاح لأول وسيط مخصص فقط.", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(bridge, { bridge = it }, label = { Text("عنوان الوسيط WSS") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(token, { token = it }, label = { Text("مفتاح الوسيط") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    }
                }
                Button(onClick = { onSaveConnectionSettings(handle, bridge, profile.developerTiktokUrl, token) }, modifier = Modifier.fillMaxWidth()) { Text("حفظ الإعدادات") }
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("تسجيل الخروج / تبديل الحساب") }
            }
        }
        item("privacy") {
            SettingsSection("الخصوصية", "البيانات وإدارة الحساب", Icons.Filled.Lock, expanded == "privacy", { select("privacy") }) {
                Text("بيانات الحساب والإجابات لا تظهر في وضع العرض.", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { legal = LegalDocument.PRIVACY }) { Text("كيف نعالج البيانات؟") }
                OutlinedButton(onClick = { confirmDelete = true }, enabled = !isDeletingData, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isDeletingData) "جارٍ حذف البيانات…" else "حذف حسابي وبياناتي", color = palette.error)
                }
            }
        }
        if (developerTools) item("developer_tools") {
            SettingsSection("أدوات المطور", "اختبارات خاصة", Icons.Filled.Science, expanded == "developer_tools", { select("developer_tools") }) {
                Button(onClick = onStartCalmSimulation, modifier = Modifier.fillMaxWidth()) { Text("محاكاة محلية") }
                OutlinedButton(onClick = onStartBurstSimulation, modifier = Modifier.fillMaxWidth()) { Text("اختبار الضغط") }
            }
        }
        item("support") {
            SettingsSection("الدعم الفني", "حلول وإرسال ملاحظات", Icons.Filled.Bolt, expanded == "support", { select("support") }) {
                SupportCenter(onOpenDeveloperTikTok)
            }
        }
        item("contact") {
            SettingsSection("تواصل مع المبدع", "ربيع العراقي · TikTok", Icons.Filled.AlternateEmail, expanded == "contact", { select("contact") }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.example.R.drawable.img_dev_rabiee_badge_1798051490312),
                        contentDescription = "صورة المطور", modifier = Modifier.size(60.dp).clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    Column(Modifier.weight(1f)) {
                        Text("ربيع العراقي", style = MaterialTheme.typography.titleMedium)
                        Text("الصفحة الرسمية للتواصل", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                    }
                }
                OutlinedButton(onClick = onOpenDeveloperTikTok, modifier = Modifier.fillMaxWidth()) { Text("فتح صفحة TikTok") }
            }
        }
        item("legal") {
            SettingsSection("الوثائق القانونية", "الاتفاقية والخصوصية والحقوق", Icons.Filled.History, expanded == "legal", { select("legal") }) {
                LegalDocument.entries.forEach { doc ->
                    TextButton(onClick = { legal = doc }, modifier = Modifier.fillMaxWidth()) { Text(doc.title) }
                }
            }
        }
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("حذف الحساب نهائياً؟") },
        text = { Text("سيُحذف الحساب والإجابات والسجل والبيانات المرتبطة به. لا يمكن التراجع.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDeleteAllData() }) { Text("حذف الحساب", color = palette.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("إلغاء") } })
}

@Composable
private fun SettingsSection(title: String, summary: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    expanded: Boolean, onToggle: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val palette = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (expanded) palette.surface else palette.background, tween(180), label = "section_tint")
    Column(Modifier.fillMaxWidth().background(bg)) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onToggle).heightIn(min = 72.dp).padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = if (expanded) palette.primary else palette.onSurfaceVariant, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.onSurface)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (expanded) "طي القسم" else "فتح القسم", tint = palette.onSurfaceVariant)
        }
        AnimatedVisibility(expanded, enter = expandVertically(tween(200)) + fadeIn(tween(150)), exit = shrinkVertically(tween(170)) + fadeOut(tween(100))) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        }
        HorizontalDivider(color = palette.outlineVariant)
    }
}

@Composable
private fun SettingsLine(label: String, value: Boolean, detail: String = "", change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(value, change)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = EspressoInk)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = UmberSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = OnEmerald, checkedTrackColor = PalmEmerald)
        )
    }
}
