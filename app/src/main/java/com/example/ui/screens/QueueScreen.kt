package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.QueueItem
import com.example.data.model.QueueItemStatus
import com.example.domain.ArabicNormalizer
import com.example.domain.BulkQueueParser
import com.example.ui.components.TaraqqubTactileButton
import com.example.ui.components.formatQueueCounter
import com.example.ui.theme.TabularNumericStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QueueScreen(
    queueItems: List<QueueItem>,
    activeIndex: Int,
    privacyMaskEnabled: Boolean,
    onTogglePrivacyMask: (Boolean) -> Unit,
    onAddAnswer: (promptLabel: String, rawAnswers: String) -> Unit,
    onAddBulkAnswers: (rawText: String, replaceExisting: Boolean) -> Unit,
    onUpdateAnswer: (item: QueueItem, promptLabel: String, rawAnswers: String) -> Unit,
    onMoveItem: (item: QueueItem, moveUp: Boolean) -> Unit,
    onDeleteItem: (item: QueueItem) -> Unit,
    onActivateItem: (index: Int) -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    var showEditor by remember { mutableStateOf(false) }
    var showBulkSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<QueueItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<QueueItem?>(null) }
    // Use immutable Set for O(1) lookups (per jetpack-compose-performance)
    var locallyRevealedIds by remember { mutableStateOf(emptySet<String>()) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        containerColor = colors.background,
        floatingActionButton = {
            if (queueItems.size < 40) {
                FloatingActionButton(
                    onClick = { editingItem = null; showEditor = true },
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier
                        .padding(bottom = 78.dp)
                        .testTag("add_queue_item_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "إضافة إجابة للطابور")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "queue_header", contentType = "header") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "طابور الإجابات",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.onBackground
                        )
                        Text(
                            text = formatQueueCounter(queueItems.size, 40),
                            style = TabularNumericStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                            color = colors.secondary
                        )
                    }

                    val animatedProgress by animateFloatAsState(
                        targetValue = (queueItems.size / 40f).coerceIn(0f, 1f),
                        animationSpec = tween(260),
                        label = "queue_progress"
                    )
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = colors.primary,
                        trackColor = colors.surfaceVariant
                    )

                    TaraqqubTactileButton(
                        text = "إدخال 40 كلمة دفعة واحدة",
                        onClick = { showBulkSheet = true },
                        leadingIcon = Icons.Filled.PlaylistAdd,
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        height = 50.dp,
                        modifier = Modifier.testTag("open_bulk_import_button")
                    )
                }
            }

            // Clean flat privacy shield row separated by hairlines
            item(key = "privacy_shield_row", contentType = "toggle") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                ) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (privacyMaskEnabled) Icons.Filled.Lock else Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = if (privacyMaskEnabled) colors.secondary else colors.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "درع خصوصية البث",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = if (privacyMaskEnabled) "الإجابات مخفية داخل الطابور أيضاً" else "تنبيه: الإجابات ظاهرة الآن",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (privacyMaskEnabled) colors.onSurfaceVariant else colors.tertiary
                                )
                            }
                        }
                        Switch(
                            checked = privacyMaskEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) locallyRevealedIds = emptySet()
                                onTogglePrivacyMask(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onPrimary,
                                checkedTrackColor = colors.primary
                            ),
                            modifier = Modifier.testTag("queue_privacy_switch")
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }

            if (isLoading && queueItems.isEmpty()) {
                item(key = "queue_loading", contentType = "state") {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = colors.primary)
                        Text("جارٍ تحميل الطابور...", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
            } else if (!errorMessage.isNullOrBlank() && queueItems.isEmpty()) {
                item(key = "queue_error", contentType = "state") {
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
                            Text("تعذّر تحميل الطابور", style = MaterialTheme.typography.titleMedium, color = colors.error, fontWeight = FontWeight.Bold)
                            Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            } else if (queueItems.isEmpty()) {
                item(key = "queue_empty", contentType = "state") {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(32.dp))
                            Text("الطابور فارغ", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                            Text(
                                "أضف أسئلة وإجابات مقبولة لتبدأ الجولة الأولى بأمان.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TaraqqubTactileButton(
                                    text = "إدخال جماعي",
                                    onClick = { showBulkSheet = true },
                                    leadingIcon = Icons.Filled.PlaylistAdd,
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                    height = 48.dp,
                                    fillMaxWidth = false,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    modifier = Modifier.testTag("empty_bulk_add_button")
                                )
                                TaraqqubTactileButton(
                                    text = "سؤال واحد",
                                    onClick = { editingItem = null; showEditor = true },
                                    leadingIcon = Icons.Filled.Add,
                                    containerColor = colors.secondaryContainer,
                                    contentColor = colors.onSecondaryContainer,
                                    borderColor = colors.secondary.copy(alpha = 0.45f),
                                    height = 48.dp,
                                    fillMaxWidth = false,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    modifier = Modifier.testTag("empty_add_answer_button")
                                )
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = queueItems,
                    key = { _, item -> item.id },
                    contentType = { _, _ -> "queue_item" }
                ) { idx, item ->
                    val isCurrent = idx == activeIndex
                    QueueItemCard(
                        item = item,
                        idx = idx,
                        isLast = idx == queueItems.lastIndex,
                        isCurrent = isCurrent,
                        privacyMaskEnabled = privacyMaskEnabled,
                        isRevealedProvider = { !privacyMaskEnabled || locallyRevealedIds.contains(item.id) },
                        onToggleReveal = {
                            locallyRevealedIds = if (locallyRevealedIds.contains(item.id)) {
                                locallyRevealedIds - item.id
                            } else {
                                locallyRevealedIds + item.id
                            }
                        },
                        onEdit = { editingItem = item; showEditor = true },
                        onMoveUp = { onMoveItem(item, true) },
                        onMoveDown = { onMoveItem(item, false) },
                        onRequestDelete = { pendingDeleteItem = item },
                        onActivate = { onActivateItem(idx) },
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .animateItem()
                    )
                }
            }
        }
    }

    pendingDeleteItem?.let { itemToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("حذف السؤال من الطابور؟", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
            },
            text = {
                Text(
                    "سيُحذف «${itemToDelete.promptLabel.ifBlank { "هذا السؤال" }}» من طابور البث.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteItem(itemToDelete)
                        pendingDeleteItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("إلغاء", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    if (showEditor) {
        QueueItemEditorDialog(
            initialItem = editingItem,
            defaultLabel = "السؤال ${queueItems.size + 1}",
            maskByDefault = privacyMaskEnabled,
            onDismiss = { showEditor = false },
            onSave = { label, answersText ->
                val target = editingItem
                if (target == null) onAddAnswer(label, answersText)
                else onUpdateAnswer(target, label, answersText)
                showEditor = false
            }
        )
    }

    if (showBulkSheet) {
        BulkQueueImportSheet(
            existingCount = queueItems.size,
            onDismiss = { showBulkSheet = false },
            onImport = { rawText, replaceExisting ->
                onAddBulkAnswers(rawText, replaceExisting)
                showBulkSheet = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QueueItemCard(
    item: QueueItem,
    idx: Int,
    isLast: Boolean,
    isCurrent: Boolean,
    privacyMaskEnabled: Boolean,
    isRevealedProvider: () -> Boolean,
    onToggleReveal: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRequestDelete: () -> Unit,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isRevealedHere = isRevealedProvider()
    val statusTint = when (item.parsedStatus) {
        QueueItemStatus.ACTIVE -> colors.primary
        QueueItemStatus.REVEALED -> colors.secondary
        QueueItemStatus.COMPLETED -> colors.primary
        QueueItemStatus.WAITING -> colors.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onActivate)
            .testTag("queue_item_card_$idx"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) colors.secondary else colors.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(if (isCurrent) colors.secondaryContainer else colors.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${idx + 1}",
                        style = TabularNumericStyle,
                        color = if (isCurrent) colors.onSecondaryContainer else statusTint
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.promptLabel.ifBlank { "السؤال ${idx + 1}" },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            maxLines = 1
                        )
                        if (isCurrent) {
                            Text(
                                text = "· النشطة",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (isRevealedHere) item.answers.joinToString(" · ")
                        else "••••• (${item.answers.size} صيغ مخفية)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRevealedHere) colors.primary else colors.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.65f))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (privacyMaskEnabled) {
                        IconButton(onClick = onToggleReveal, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = if (isRevealedHere) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (isRevealedHere) "إخفاء الإجابة" else "إظهار الإجابة",
                                tint = if (isRevealedHere) colors.tertiary else colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "تعديل", tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onMoveUp, enabled = idx > 0, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "تحريك للأعلى", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = !isLast, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "تحريك للأسفل", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onRequestDelete, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف", tint = colors.error, modifier = Modifier.size(20.dp))
                    }
                }

                TextButton(onClick = onActivate) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تشغيل", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BulkQueueImportSheet(
    existingCount: Int,
    onDismiss: () -> Unit,
    onImport: (rawText: String, replaceExisting: Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var bulkInput by rememberSaveable { mutableStateOf("") }
    var replaceExisting by rememberSaveable { mutableStateOf(existingCount >= 40) }
    val parsed = remember(bulkInput) { BulkQueueParser.parseBulkEntries(bulkInput, maxItems = 40) }
    val availableSlots = if (replaceExisting) 40 else (40 - existingCount).coerceAtLeast(0)
    val effectiveCount = parsed.size.coerceAtMost(availableSlots)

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "إدخال جماعي (40 كلمة)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface
                )
                Text(
                    text = formatQueueCounter(effectiveCount, availableSlots),
                    style = TabularNumericStyle,
                    color = colors.secondary
                )
            }

            OutlinedTextField(
                value = bulkInput,
                onValueChange = { bulkInput = it },
                label = { Text("الصق الكلمات (سطر جديد أو فاصلة ، بين كل سؤال)") },
                placeholder = { Text("بغداد\nالبصرة\nأربيل\nالموصل\nالنجف") },
                minLines = 5,
                maxLines = 9,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bulk_answers_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.outline,
                    focusedLabelColor = colors.primary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "استبدال الطابور الحالي",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Switch(
                    checked = replaceExisting,
                    onCheckedChange = { replaceExisting = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = colors.onPrimary, checkedTrackColor = colors.primary),
                    modifier = Modifier.testTag("bulk_replace_switch")
                )
            }

            TaraqqubTactileButton(
                text = if (effectiveCount > 0) "توزيع على $effectiveCount سؤال" else "أضف كلمة واحدة على الأقل",
                onClick = { onImport(bulkInput, replaceExisting) },
                enabled = effectiveCount > 0,
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                height = 52.dp,
                modifier = Modifier.testTag("confirm_bulk_import_button")
            )
        }
    }
}

@Composable
private fun QueueItemEditorDialog(
    initialItem: QueueItem?,
    defaultLabel: String,
    maskByDefault: Boolean,
    onDismiss: () -> Unit,
    onSave: (promptLabel: String, rawAnswers: String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var promptLabel by remember { mutableStateOf(initialItem?.promptLabel ?: defaultLabel) }
    var answersInput by remember { mutableStateOf(initialItem?.answers?.joinToString("، ") ?: "") }
    var maskInput by remember { mutableStateOf(maskByDefault) }
    val parsedVariants = remember(answersInput) { BulkQueueParser.parseSingleItemVariants(answersInput) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = if (initialItem == null) "إضافة إجابة للطابور" else "تعديل إجابة",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = promptLabel,
                    onValueChange = {
                        promptLabel = ArabicNormalizer.takeCodePoints(
                            it,
                            ArabicNormalizer.MAX_PROMPT_LABEL_CODE_POINTS
                        )
                    },
                    label = { Text("عنوان السؤال (آمن للعرض)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outline
                    )
                )

                OutlinedTextField(
                    value = answersInput,
                    onValueChange = { answersInput = it },
                    label = { Text("الإجابات المقبولة (افصل بفاصلة ، أو |)") },
                    placeholder = { Text("مثال: بغداد، مدينة بغداد") },
                    visualTransformation = if (maskInput) PasswordVisualTransformation() else VisualTransformation.None,
                    trailingIcon = {
                        IconButton(onClick = { maskInput = !maskInput }) {
                            Icon(
                                imageVector = if (maskInput) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = "إظهار أو إخفاء أثناء الكتابة",
                                tint = colors.primary
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_editor_answers_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outline
                    )
                )

                Text(
                    text = if (maskInput) "الكتابة مخفية لحمايتك أثناء البث." else "حتى 10 صيغ مقبولة لنفس السؤال.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (maskInput) colors.secondary else colors.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(promptLabel, answersInput) },
                enabled = parsedVariants.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                modifier = Modifier.testTag("queue_editor_save_button")
            ) {
                Text("حفظ آمن", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = colors.onSurfaceVariant)
            }
        }
    )
}
