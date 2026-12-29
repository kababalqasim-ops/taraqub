package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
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
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firestore.TaraqqubRepository
import com.example.data.model.AppAppearance
import com.example.data.model.RoundHistory
import com.example.data.model.RoundMode
import com.example.data.model.SupportCategory
import com.example.data.model.UserProfile
import com.example.domain.ArabicMatchingOptions
import com.example.domain.ArabicNormalizer
import com.example.domain.FastestAnswerStat
import com.example.domain.RoundAnalytics
import com.example.domain.TopAnswererStat
import com.example.ui.components.DeveloperAttributionFooter
import com.example.ui.components.LegalDocumentDialog
import com.example.ui.components.LegalDocumentType
import com.example.ui.components.RankNumberBadge
import com.example.ui.components.SupportCenterSheet
import com.example.ui.components.TaraqqubTactileButton
import com.example.ui.components.formatDeltaSeconds
import com.example.ui.theme.TabularNumericStyle
import kotlinx.coroutines.delay

@Composable
fun HistoryScreen(
    rounds: List<RoundHistory>,
    onDeleteRound: (String) -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val visibleRounds = remember(rounds, nowMs) {
        val cutoff = nowMs - TaraqqubRepository.ROUND_TTL_MS
        rounds.filter { round ->
            val createdMs = round.createdAt?.toDate()?.time ?: nowMs
            createdMs >= cutoff
        }
    }
    val analytics = remember(visibleRounds) { RoundAnalytics.compute(visibleRounds, limit = 5) }
    var showAnalytics by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "history_header", contentType = "header") {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "سجل الأسئلة",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.onBackground
                )

                // Segmented tab control (Spliced flat track)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(false to "السجل", true to "التحليلات")
                    tabs.forEach { (isAnalyticsTab, label) ->
                        val isSelected = showAnalytics == isAnalyticsTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) colors.surface else Color.Transparent)
                                .clickable { showAnalytics = isAnalyticsTab }
                                .semantics { selected = isSelected }
                                .testTag(if (isAnalyticsTab) "history_tab_analytics" else "history_tab_list"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        if (isLoading && visibleRounds.isEmpty()) {
            item(key = "history_loading", contentType = "state") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = colors.primary)
                    Text("جارٍ تحميل سجل الأسئلة...", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        } else if (!errorMessage.isNullOrBlank() && visibleRounds.isEmpty()) {
            item(key = "history_error", contentType = "state") {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.errorContainer,
                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.30f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("تعذّر تحميل سجل الأسئلة", style = MaterialTheme.typography.titleMedium, color = colors.error, fontWeight = FontWeight.Bold)
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        } else if (showAnalytics) {
            if (analytics.isEmpty) {
                item(key = "analytics_empty", contentType = "state") {
                    EmptyHistoryPlaceholder(
                        icon = Icons.Filled.EmojiEvents,
                        title = "لا توجد بيانات بعد",
                        subtitle = "ستظهر هنا إحصاءات أكثر المشاركين إجابةً وأسرع الإجابات.",
                        modifier = Modifier.widthIn(max = 680.dp)
                    )
                }
            } else {
                item(key = "top_answerers", contentType = "analytics") {
                    TopAnswerersCard(stats = analytics.topAnswerers, modifier = Modifier.widthIn(max = 680.dp))
                }
                item(key = "fastest_answers", contentType = "analytics") {
                    FastestAnswersCard(stats = analytics.fastestAnswers, modifier = Modifier.widthIn(max = 680.dp))
                }
            }
        } else if (visibleRounds.isEmpty()) {
            item(key = "history_empty", contentType = "state") {
                EmptyHistoryPlaceholder(
                    icon = Icons.Filled.History,
                    title = "لا توجد أسئلة محفوظة",
                    subtitle = "تُحفظ نتائج آخر 30 دقيقة فقط لحماية خصوصية البث.",
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }
        } else {
            items(
                items = visibleRounds,
                key = { it.id },
                contentType = { "round_history" }
            ) { round ->
                val isSim = round.parsedMode == RoundMode.SIMULATION
                val winners = round.parsedWinners()
                val createdMs = round.createdAt?.toDate()?.time ?: nowMs
                val remainingMinutes = (((createdMs + TaraqqubRepository.ROUND_TTL_MS) - nowMs) / 60_000L)
                    .coerceIn(1L, 30L)

                Surface(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .animateItem(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = round.promptLabel.ifBlank { "سؤال مكتمل" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "${if (isSim) "محاكاة" else "مباشر"}  ·  متبقٍ $remainingMinutes د",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSim) colors.tertiary else colors.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteRound(round.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف السؤال", tint = colors.onSurfaceVariant)
                            }
                        }

                        HorizontalDivider(color = colors.outlineVariant)

                        if (winners.isEmpty()) {
                            Text("لم يُسجّل فائزون", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        } else {
                            winners.take(5).forEach { w ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "#${w.rank}",
                                            style = TabularNumericStyle.copy(textDirection = TextDirection.Ltr),
                                            color = if (w.rank == 1L) colors.secondary else colors.primary
                                        )
                                        Text(
                                            text = "@${w.username.trimStart('@')}",
                                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = formatDeltaSeconds(w.deltaMs),
                                        style = TabularNumericStyle,
                                        color = if (w.rank == 1L) colors.secondary else colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryPlaceholder(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(32.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun TopAnswerersCard(
    stats: List<TopAnswererStat>,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("analytics_top_answerers_card"),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(20.dp))
                Text("أكثر 5 إجابةً", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            }

            HorizontalDivider(color = colors.outlineVariant)

            stats.forEachIndexed { idx, stat ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RankNumberBadge(rank = stat.rank, size = 28.dp)
                    Text(
                        text = "@${stat.username.trimStart('@')}",
                        style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${stat.correctCount} إجابة",
                        style = TabularNumericStyle,
                        color = if (stat.rank == 1) colors.secondary else colors.primary
                    )
                }
                if (idx < stats.lastIndex) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))
                }
            }
        }
    }
}

@Composable
private fun FastestAnswersCard(
    stats: List<FastestAnswerStat>,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("analytics_fastest_card"),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Speed, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                Text("أسرع 5 إجابات", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            }

            HorizontalDivider(color = colors.outlineVariant)

            stats.forEachIndexed { idx, stat ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RankNumberBadge(rank = stat.rank, size = 28.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "@${stat.username.trimStart('@')}",
                            style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stat.questionLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = formatDeltaSeconds(stat.deltaMs),
                        style = TabularNumericStyle,
                        color = if (stat.rank == 1) colors.secondary else colors.primary
                    )
                }
                if (idx < stats.lastIndex) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.7f))
                }
            }
        }
    }
}

/**
 * Settings as a clean vertical index of tasks separated by fine horizontal dividers (DESIGN.md).
 * One tap reveals each category — zero nested boxes-within-boxes, full light/dark parity,
 * and sensitive account data collapsed by default for broadcast safety.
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
    matchingOptions: ArabicMatchingOptions = ArabicMatchingOptions.DEFAULT_SMART,
    onUpdateMatchingOptions: (ArabicMatchingOptions) -> Unit = {},
    roundWinnerLimit: Int = 200,
    onUpdateRoundWinnerLimit: (Int) -> Unit = {},
    appearance: AppAppearance = AppAppearance.SYSTEM,
    onAppearanceChange: (AppAppearance) -> Unit = {},
    isSubmittingSupport: Boolean = false,
    onSubmitSupportReport: (SupportCategory, String, (String) -> Unit) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()

    var tiktokDraft by remember(profile.tiktokUsername) { mutableStateOf(profile.tiktokUsername) }
    var wssUrlDraft by remember(profile.wssBridgeUrl) { mutableStateOf(profile.wssBridgeUrl) }
    var apiKeyDraft by remember(initialApiKey) { mutableStateOf(initialApiKey) }
    var showApiKey by remember { mutableStateOf(false) }

    var showMatchingLabTab by rememberSaveable { mutableStateOf(false) }
    var showTestsTab by rememberSaveable { mutableStateOf(false) }
    var showPrivateTab by rememberSaveable { mutableStateOf(false) }
    var showServerTab by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var activeLegalDoc by rememberSaveable { mutableStateOf<LegalDocumentType?>(null) }
    var showSupportSheet by rememberSaveable { mutableStateOf(false) }

    var ignoredWordsDraft by remember(matchingOptions.ignoredWords) {
        mutableStateOf(matchingOptions.ignoredWords.joinToString("، "))
    }
    var testerAnswerDraft by rememberSaveable { mutableStateOf("بغداد | مدينة بغداد") }
    var testerCommentDraft by rememberSaveable { mutableStateOf("الجواب: بغدااااد!") }

    val effectiveTesterOptions = remember(
        profile.smartArabicMatch,
        profile.equivalentDigits,
        profile.equivalentCommas,
        matchingOptions
    ) {
        if (profile.smartArabicMatch) {
            matchingOptions.copy(
                equivalentDigits = profile.equivalentDigits,
                equivalentCommas = profile.equivalentCommas
            )
        } else {
            ArabicMatchingOptions.EXACT
        }
    }
    val testerResult = remember(testerAnswerDraft, testerCommentDraft, effectiveTesterOptions) {
        val variants = testerAnswerDraft.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        ArabicNormalizer.testMatch(variants, testerCommentDraft, effectiveTesterOptions)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.primary,
        unfocusedBorderColor = colors.outline,
        focusedLabelColor = colors.primary,
        cursorColor = colors.primary
    )

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "settings_header", contentType = "header") {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("الإعدادات", style = MaterialTheme.typography.displaySmall, color = colors.onBackground)

                // Appearance Mode Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                    Text("مظهر التطبيق", style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AppAppearance.entries.forEach { option ->
                        val isSelected = option == appearance
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) colors.surface else Color.Transparent)
                                .clickable { onAppearanceChange(option) }
                                .semantics { selected = isSelected }
                                .testTag("appearance_${option.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Section 1: Display & Matching Controls (Flat hairline-divided vertical index)
        item(key = "display_section", contentType = "index_section") {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
            ) {
                SettingsSectionHeader("العرض والمطابقة")
                ToggleRow(
                    title = "إظهار صور المتابعين",
                    subtitle = "أوقفها للسرعة القصوى في البثوث المزدحمة",
                    checked = profile.showAvatars,
                    onCheckedChange = { onToggleSetting("showAvatars", it) }
                )
                HorizontalDivider(color = colors.outlineVariant)
                ToggleRow(
                    title = "مطابقة ذكية للعربية",
                    subtitle = "يتجاهل الهمزات والتشكيل والفرق بين ة وه",
                    checked = profile.smartArabicMatch,
                    onCheckedChange = { onToggleSetting("smartArabicMatch", it) }
                )
                HorizontalDivider(color = colors.outlineVariant)
                ToggleRow(
                    title = "إخفاء الإجابات في الطابور",
                    subtitle = "يبقي الإجابات مخفية أثناء التجهيز",
                    checked = profile.privacyMaskInQueue,
                    onCheckedChange = { onToggleSetting("privacyMaskInQueue", it) }
                )
                HorizontalDivider(color = colors.outlineVariant)
                ToggleRow(
                    title = "منع تصوير الشاشة",
                    subtitle = "يمنع لقطات وتسجيل شاشة التطبيق",
                    checked = screenPrivacyEnabled,
                    onCheckedChange = onToggleScreenPrivacy
                )
                HorizontalDivider(color = colors.outlineVariant)
                ToggleRow(
                    title = "الانتقال التلقائي",
                    subtitle = "يجهّز السؤال التالي بعد الحفظ",
                    checked = profile.autoAdvanceQueue,
                    onCheckedChange = { onToggleSetting("autoAdvanceQueue", it) }
                )
                HorizontalDivider(color = colors.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("اختيار أسرع خادم تلقائياً", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Text(
                            "يفحص التطبيق عدة خوادم مشفّرة ويعتمد الأسرع فوراً",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
        }

        // Section 2: Expandable Task Index (Advanced Matching, Tests, Private Account)
        item(key = "collapsible_index", contentType = "index_section") {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
                SettingsSectionHeader("التحكم المتقدم والأدوات")

                // Row: Advanced Matching Lab
                ExpandableIndexHeader(
                    icon = Icons.Filled.Tune,
                    iconTint = colors.primary,
                    title = "قواعد المطابقة المتقدمة وتجربتها",
                    subtitle = if (profile.smartArabicMatch) "مطابقة حتمية بدون ذكاء اصطناعي" else "المطابقة الذكية متوقفة — تُطبّق الحرفية",
                    expanded = showMatchingLabTab,
                    onToggle = { showMatchingLabTab = !showMatchingLabTab },
                    testTag = "toggle_matching_rules_tab"
                )
                AnimatedVisibility(
                    visible = showMatchingLabTab,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier.padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "الحد الأقصى للفائزين في الجولة ($roundWinnerLimit)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface
                            )
                            val presets = listOf(1, 3, 5, 10, 20, 50, 200)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                presets.forEach { preset ->
                                    val isSelected = roundWinnerLimit == preset
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .clickable { onUpdateRoundWinnerLimit(preset) }
                                            .testTag("winner_limit_preset_$preset"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) colors.primary else colors.surfaceVariant,
                                        border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = preset.toString(),
                                                style = TabularNumericStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                                                color = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("توحيد الهمزات", "أ / إ / آ / ٱ ← ا ، ؤ ← و ، ئ ← ي", matchingOptions.ignoreHamza) {
                            onUpdateMatchingOptions(matchingOptions.copy(ignoreHamza = it))
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("توحيد التاء المربوطة والألف المقصورة", "ة ← ه ، ى ← ي", matchingOptions.unifyTaaAndYa) {
                            onUpdateMatchingOptions(matchingOptions.copy(unifyTaaAndYa = it))
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("تجاهل التشكيل والحركات", "يتجاهل الفتحة والضمة والكسرة والشدّة", matchingOptions.ignoreDiacritics) {
                            onUpdateMatchingOptions(matchingOptions.copy(ignoreDiacritics = it))
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("تجاهل التطويل (الكشيدة)", "يزيل رمز التطويل (ـ) داخل الكلمة", matchingOptions.ignoreTatweel) {
                            onUpdateMatchingOptions(matchingOptions.copy(ignoreTatweel = it))
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("ضغط الحروف المكرّرة (اختياري)", "بغدااااد ← بغداد", matchingOptions.collapseElongation) {
                            onUpdateMatchingOptions(matchingOptions.copy(collapseElongation = it))
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("تجاهل علامات الترقيم والنقاط", "يتجاهل النقاط وعلامات التعجّب والاستفهام", matchingOptions.ignorePunctuation) {
                            onUpdateMatchingOptions(matchingOptions.copy(ignorePunctuation = it))
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("توحيد الفواصل (متزامن)", "يعامل (، / ؛) مثل (, / ;)", profile.equivalentCommas) {
                            onToggleSetting("equivalentCommas", it)
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("توحيد الأرقام العربية والفارسية (متزامن)", "٠-٩ و ۰-۹ ← 0-9", profile.equivalentDigits) {
                            onToggleSetting("equivalentDigits", it)
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("إزالة الرمز @", "يتجاهل @ داخل تعليقات الإجابة", matchingOptions.stripAtSymbol) {
                            onUpdateMatchingOptions(matchingOptions.copy(stripAtSymbol = it))
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                        ToggleRow("ضغط المسافات الزائدة", "يحوّل المسافات المتعددة إلى مسافة واحدة", matchingOptions.collapseWhitespace) {
                            onUpdateMatchingOptions(matchingOptions.copy(collapseWhitespace = it))
                        }

                        OutlinedTextField(
                            value = ignoredWordsDraft,
                            onValueChange = { ignoredWordsDraft = it.take(240) },
                            label = { Text("كلمات مستثناة اختيارية (افصل بفاصلة)") },
                            placeholder = { Text("مثال: الجواب، هو، هي") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors
                        )
                        TaraqqubTactileButton(
                            text = "حفظ الكلمات المستثناة",
                            onClick = {
                                onUpdateMatchingOptions(
                                    matchingOptions.copy(ignoredWords = ArabicNormalizer.parseIgnoredWords(ignoredWordsDraft))
                                )
                            },
                            leadingIcon = Icons.Filled.Save,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            height = 48.dp,
                            modifier = Modifier.testTag("save_ignored_words_button")
                        )

                        HorizontalDivider(color = colors.outlineVariant)
                        Text("اختبار القواعد الفوري", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                        OutlinedTextField(
                            value = testerAnswerDraft,
                            onValueChange = { testerAnswerDraft = it.take(240) },
                            label = { Text("الإجابات المقبولة (افصل بـ |)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors
                        )
                        OutlinedTextField(
                            value = testerCommentDraft,
                            onValueChange = { testerCommentDraft = it.take(240) },
                            label = { Text("تعليق تجريبي من متابع") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (testerResult.matched) colors.primaryContainer else colors.errorContainer,
                            border = BorderStroke(
                                1.dp,
                                if (testerResult.matched) colors.primary.copy(alpha = 0.25f) else colors.error.copy(alpha = 0.25f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (testerResult.matched) "مطابقة (${testerResult.matchedVariant.orEmpty()})" else "غير مطابقة",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (testerResult.matched) colors.onPrimaryContainer else colors.error,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "التعليق بعد التطبيع: ${testerResult.normalizedComment.ifEmpty { "—" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                                Text(
                                    text = "الإجابات بعد التطبيع: ${testerResult.normalizedVariants.joinToString(" | ").ifEmpty { "—" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)

                // Row: Simulation & Stress Tests
                ExpandableIndexHeader(
                    icon = Icons.Filled.Science,
                    iconTint = colors.tertiary,
                    title = "أدوات الاختبار والتجربة",
                    subtitle = "محاكاة محلية هادئة أو عالية الضغط",
                    expanded = showTestsTab,
                    onToggle = { showTestsTab = !showTestsTab },
                    testTag = "toggle_test_tools_tab"
                )
                AnimatedVisibility(
                    visible = showTestsTab,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaraqqubTactileButton(
                            text = "تجربة هادئة",
                            onClick = onStartCalmSimulation,
                            leadingIcon = Icons.Filled.Science,
                            containerColor = colors.secondaryContainer,
                            contentColor = colors.onSecondaryContainer,
                            borderColor = colors.secondary.copy(alpha = 0.45f),
                            height = 48.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_start_simulation_button")
                        )
                        TaraqqubTactileButton(
                            text = "اختبار زخم",
                            onClick = onStartBurstSimulation,
                            leadingIcon = Icons.Filled.Bolt,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            borderColor = colors.primary.copy(alpha = 0.30f),
                            height = 48.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_start_burst_simulation_button")
                        )
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)

                // Row: Private Account & Sensitive Controls (collapsed by default!)
                ExpandableIndexHeader(
                    icon = Icons.Filled.Lock,
                    iconTint = colors.secondary,
                    title = "الحساب والخصوصية",
                    subtitle = if (showPrivateTab) "بيانات خاصة — أغلقها قبل مشاركة الشاشة" else "مخفي عن البث · اضغط للفتح",
                    subtitleTint = if (showPrivateTab) colors.tertiary else colors.onSurfaceVariant,
                    expanded = showPrivateTab,
                    onToggle = { showPrivateTab = !showPrivateTab },
                    testTag = "toggle_private_settings_tab"
                )
                AnimatedVisibility(
                    visible = showPrivateTab,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier.padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = profile.email.ifBlank { "حساب Google موثّق" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                                color = colors.onPrimaryContainer
                            )
                        }

                        OutlinedTextField(
                            value = tiktokDraft,
                            onValueChange = { tiktokDraft = it.take(36) },
                            label = { Text("اسم حسابك على تيك توك") },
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
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { showServerTab = !showServerTab },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "خوادم إضافية ومفتاح البث (اختياري)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (showServerTab) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "عرض خيارات الخوادم",
                                tint = colors.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(
                            visible = showServerTab,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it.take(240) },
                                    label = { Text("مفتاح خدمة البث (اختياري)") },
                                    leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = colors.secondary) },
                                    trailingIcon = {
                                        IconButton(onClick = { showApiKey = !showApiKey }) {
                                            Icon(
                                                if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = "إظهار أو إخفاء المفتاح"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors
                                )
                                OutlinedTextField(
                                    value = wssUrlDraft,
                                    onValueChange = { wssUrlDraft = it.take(240) },
                                    label = { Text("روابط خوادم إضافية (افصل بفاصلة)") },
                                    placeholder = {
                                        Text(
                                            "wss://relay1.example.com, wss://relay2.example.com",
                                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr)
                                        )
                                    },
                                    textStyle = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                                    singleLine = false,
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors
                                )
                                Text(
                                    text = "ملاحظة: قراءة تعليقات البث المباشر تعتمد على خوادم WSS وسيطة من طرف ثالث وليست واجهة رسمية عامة من TikTok.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        TaraqqubTactileButton(
                            text = "حفظ الإعدادات",
                            onClick = {
                                onSaveConnectionSettings(
                                    tiktokDraft,
                                    wssUrlDraft,
                                    UserProfile.DEFAULT_DEV_TIKTOK_URL,
                                    apiKeyDraft
                                )
                            },
                            leadingIcon = Icons.Filled.Save,
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            height = 50.dp,
                            modifier = Modifier.testTag("save_settings_button")
                        )

                        HorizontalDivider(color = colors.outlineVariant)

                        TaraqqubTactileButton(
                            text = "تسجيل الخروج",
                            onClick = onSignOut,
                            leadingIcon = Icons.AutoMirrored.Filled.Logout,
                            containerColor = colors.surface,
                            contentColor = colors.onSurface,
                            borderColor = colors.outline,
                            height = 50.dp,
                            modifier = Modifier.testTag("sign_out_button")
                        )

                        TaraqqubTactileButton(
                            text = if (isDeletingData) "جارٍ مسح البيانات..." else "حذف جميع بياناتي نهائياً",
                            onClick = { showDeleteConfirm = true },
                            leadingIcon = Icons.Filled.DeleteOutline,
                            enabled = !isDeletingData,
                            containerColor = colors.errorContainer,
                            contentColor = colors.error,
                            lipColor = colors.error.copy(alpha = 0.25f),
                            borderColor = colors.error.copy(alpha = 0.35f),
                            height = 50.dp,
                            modifier = Modifier.testTag("delete_all_data_button")
                        )
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
        }

        // Section 3: Legal Documents & Support Center Index
        item(key = "legal_support_index", contentType = "index_section") {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
            ) {
                SettingsSectionHeader("القانونية والدعم")
                LegalDocumentType.entries.forEach { doc ->
                    SimpleIndexRow(
                        icon = Icons.Filled.Policy,
                        title = doc.title,
                        onClick = { activeLegalDoc = doc }
                    )
                    HorizontalDivider(color = colors.outlineVariant)
                }
                SimpleIndexRow(
                    icon = Icons.Filled.SupportAgent,
                    title = "مركز الدعم والبلاغات",
                    iconTint = colors.secondary,
                    onClick = { showSupportSheet = true },
                    modifier = Modifier.testTag("open_support_center_button")
                )
                HorizontalDivider(color = colors.outlineVariant)
            }
        }

        // Featured Iraqi Developer Attribution
        item(key = "developer_footer", contentType = "footer") {
            DeveloperAttributionFooter(
                onOpenTikTok = onOpenDeveloperTikTok,
                featured = true,
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("حذف جميع البيانات والحساب نهائياً؟", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
            },
            text = {
                Text(
                    "سيتم حذف طابور الإجابات وسجل الأسئلة وبيانات حسابك وحساب الدخول نهائياً ثم تسجيل الخروج.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError),
                    modifier = Modifier.testTag("confirm_delete_all_data_button")
                ) {
                    Text("نعم، احذف نهائياً", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("إلغاء", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    activeLegalDoc?.let { doc ->
        LegalDocumentDialog(
            documentType = doc,
            onDismiss = { activeLegalDoc = null }
        )
    }

    if (showSupportSheet) {
        SupportCenterSheet(
            isSubmitting = isSubmittingSupport,
            onDismiss = { showSupportSheet = false },
            onSubmitReport = { category, message, onSuccess ->
                onSubmitSupportReport(category, message, onSuccess)
            },
            onOpenDeveloperTikTok = onOpenDeveloperTikTok
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        HorizontalDivider(color = colors.outline)
    }
}

@Composable
private fun SimpleIndexRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.primary
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ExpandableIndexHeader(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    subtitleTint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onToggle)
            .padding(vertical = 12.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = subtitleTint)
            }
        }
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (expanded) "إخفاء القسم" else "عرض القسم",
            tint = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary
            )
        )
    }
}
