package com.example.ui.screens

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Checkbox
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.state.QuestionWrite
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.domain.BulkQueueParser
import com.example.ui.components.TaraqqubTactileButton
import com.example.ui.components.formatQueueCounter
import com.example.ui.theme.AlabasterCanvas
import com.example.ui.theme.CamelGold
import com.example.ui.theme.CamelGoldDeep
import com.example.ui.theme.CamelGoldSoft
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.OchreWarning
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.PalmEmeraldSoft
import com.example.ui.theme.ReadexProFont
import com.example.ui.theme.SandBorder
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.SurfaceIvory
import com.example.ui.theme.SurfaceSand
import com.example.ui.theme.UmberSecondary

@OptIn(ExperimentalMaterial3Api::class)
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
    modifier: Modifier = Modifier,
    write: QuestionWrite = QuestionWrite(),
    clearError: () -> Unit = {},
    syncIssue: String? = null,
    retry: () -> Unit = {},
    loading: Boolean = false
) {
    var editor by remember { mutableStateOf(false) }
    var bulk by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<QueueItem?>(null) }
    var deleting by remember { mutableStateOf<QueueItem?>(null) }
    var observed by remember { mutableStateOf(write.completed) }
    LaunchedEffect(write.completed) { if (observed != write.completed) { observed = write.completed; editor = false; bulk = false } }
    val palette = MaterialTheme.colorScheme
    LazyColumn(modifier.fillMaxSize().statusBarsPadding().background(palette.background),
        contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("الإجابات", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                Text("${queueItems.size} / 40", style = MaterialTheme.typography.labelLarge, color = palette.onSurfaceVariant)
            }
            val progress by animateFloatAsState((queueItems.size / 40f).coerceIn(0f, 1f), tween(220), label = "queue_capacity")
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { clearError(); editing = null; editor = true }, enabled = !loading && queueItems.size < 40 && !write.busy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_queue_item_fab"), shape = RoundedCornerShape(4.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)); Text("إضافة")
                }
                OutlinedButton(onClick = { clearError(); bulk = true }, enabled = !loading && !write.busy, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(4.dp)) { Text("إدخال جماعي") }
            }
        }
        if (syncIssue != null) item { Text(syncIssue, color = palette.error); TextButton(onClick = retry) { Text("إعادة المحاولة") } }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("إخفاء الإجابات", modifier = Modifier.weight(1f))
                Switch(privacyMaskEnabled, onTogglePrivacyMask)
            }
            HorizontalDivider()
        }
        if (loading) item {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text("جارٍ تحميل الإجابات…", style = MaterialTheme.typography.bodyMedium, color = palette.onSurfaceVariant)
        } else if (queueItems.isEmpty() && syncIssue == null) item {
            Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("جهّز إجابتك الأولى", style = MaterialTheme.typography.headlineSmall)
                Text("أضف الصيغ التي تقبلها في الجولة.", color = palette.onSurfaceVariant)

            }
        }
        itemsIndexed(queueItems, key = { _, item -> item.id }) { index, item ->
            val selected = activeIndex == index
            var menu by remember { mutableStateOf(false) }
            val tint by animateColorAsState(if (selected) palette.primaryContainer else palette.surface, tween(180), label = "queue_selection")
            val ink = if (selected) palette.onPrimaryContainer else palette.onSurface
            Column(Modifier.fillMaxWidth().background(tint).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${index+1}", color = ink, style = MaterialTheme.typography.headlineSmall,
                        fontFamily = com.example.ui.theme.ReadexProFont)
                    Column(Modifier.weight(1f)) {
                        Text(if (selected) "الجولة الحالية" else "الجولة ${index+1}", color = ink, style = MaterialTheme.typography.titleMedium)
                        Text(if (privacyMaskEnabled) "${item.answers.size} صيغة مخفية" else item.answers.joinToString("  ·  "),
                            color = if (selected) ink else palette.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Box {
                        IconButton(onClick = { menu = true }, enabled = !write.busy) { Icon(Icons.Filled.MoreVert, "خيارات الجولة", tint = ink) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("نقل لأعلى") }, leadingIcon = { Icon(Icons.Filled.ArrowUpward, null) },
                                enabled = index > 0, onClick = { menu = false; onMoveItem(item, true) })
                            DropdownMenuItem(text = { Text("نقل لأسفل") }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) },
                                enabled = index < queueItems.lastIndex, onClick = { menu = false; onMoveItem(item, false) })
                            DropdownMenuItem(text = { Text("حذف الجولة", color = palette.error) }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = palette.error) },
                                onClick = { menu = false; deleting = item })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { clearError(); editing = item; editor = true }, enabled = !write.busy) { Text("تعديل") }
                    TextButton(onClick = { onActivateItem(index) }, enabled = !write.busy) { Text(if (selected) "فتح الجولة" else "اختيار الجولة") }
                }
            }
        }

    }
    if (editor) QueueItemEditorDialog(write, editing, "الجولة ${queueItems.size+1}", privacyMaskEnabled, { if (!write.busy) editor=false }) { label, answers ->
        editing?.let { onUpdateAnswer(it, label, answers) } ?: onAddAnswer(label, answers)
    }
    if (bulk) {
        var text by remember { mutableStateOf("") }
        var replace by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { if(!write.busy) bulk=false }, title = { Text("إدخال جماعي") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("كل سطر يمثل جولة مستقلة. تُحفظ الفواصل والرموز كما هي.")
                    OutlinedTextField(text, { text=it }, minLines = 5, modifier = Modifier.fillMaxWidth(), label = { Text("الإجابات، سطر لكل جولة") }, enabled = !write.busy)
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(replace, { replace=it }, enabled = !write.busy); Text("استبدال الإجابات الحالية") }
                    write.error?.let { Text(it, color = palette.error) }
                }
            }, confirmButton = { Button(onClick = { onAddBulkAnswers(text, replace) }, enabled = text.isNotBlank() && !write.busy) { Text(if(write.busy) "جارٍ الحفظ…" else "حفظ") } },
            dismissButton = { TextButton(onClick = { bulk=false }, enabled = !write.busy) { Text("إلغاء") } })
    }
    deleting?.let { item ->
        AlertDialog(onDismissRequest = { deleting=null }, title = { Text("حذف الجولة؟") },
            confirmButton = { TextButton(onClick = { deleting=null; onDeleteItem(item) }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { deleting=null }) { Text("إلغاء") } })
    }
}

@Composable
private fun QueueItemEditorDialog(
    write: QuestionWrite,
    initialItem: QueueItem?,
    defaultLabel: String,
    maskByDefault: Boolean,
    onDismiss: () -> Unit,
    onSave: (promptLabel: String, rawAnswers: String) -> Unit
) {
    val variants = remember { mutableStateListOf<String>().apply {
        addAll(initialItem?.answers?.take(10).orEmpty().ifEmpty { listOf("") })
    } }
    var masked by remember { mutableStateOf(maskByDefault) }
    AlertDialog(
        onDismissRequest = { if (!write.busy) onDismiss() },
        shape = RoundedCornerShape(4.dp),
        title = { Text(if (initialItem == null) "إعداد الإجابات" else "تعديل الإجابات") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("الصيغ المقبولة", modifier = Modifier.weight(1f))
                    IconButton(onClick = { masked = !masked }) {
                        Icon(if (masked) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, "إظهار أو إخفاء الإجابات")
                    }
                }
                variants.forEachIndexed { index, value ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value, { variants[index] = it.replace("\n", " ").replace("\r", " ") },
                            enabled = !write.busy, singleLine = false, minLines = 1, maxLines = 3, modifier = Modifier.weight(1f).testTag("queue_editor_answers_input"),
                            label = { Text("صيغة ${index + 1}") },
                            visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
                            shape = RoundedCornerShape(4.dp))
                        if (variants.size > 1) TextButton(onClick = { variants.removeAt(index) }, enabled = !write.busy) { Text("حذف") }
                    }
                }
                TextButton(onClick = { variants.add("") }, enabled = !write.busy && variants.size < 10) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)); Text("إضافة صيغة مقبولة أخرى")
                }
                Text("حتى 20 كلمة لكل صيغة. تقبل الحروف والأرقام والرموز.", style = MaterialTheme.typography.bodySmall)
                write.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(initialItem?.promptLabel ?: defaultLabel, variants.joinToString("\n")) },
                enabled = !write.busy && variants.any { it.isNotBlank() },
                modifier = Modifier.testTag("queue_editor_save_button")) {
                Text(if (write.busy) "جارٍ الحفظ…" else "حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !write.busy) { Text("إلغاء") } }
    )
}
