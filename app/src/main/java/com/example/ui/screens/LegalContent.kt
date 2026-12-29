package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal enum class LegalDocument(val title: String, val asset: String) {
    TERMS("اتفاقية المستخدم وسياسة الاستخدام", "terms"),
    PRIVACY("سياسة الخصوصية", "privacy"),
    RIGHTS("حقوق الملكية الفكرية", "rights")
}

/** The packaged Markdown is synced from public/legal via tools/sync_legal_documents.py. */
@Composable
internal fun LegalDocumentDialog(document: LegalDocument, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lines = remember(document) {
        runCatching {
            context.assets.open("legal/${document.asset}.md").bufferedReader(Charsets.UTF_8).use { it.readLines() }
        }.getOrElse { emptyList() }
    }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(document.title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lines.isEmpty()) Text("تعذّر تحميل الوثيقة. راجع صفحة المطور.", color = MaterialTheme.colorScheme.error)
                else lines.forEach { line ->
                    when {
                        line.startsWith("# ") || line.isBlank() -> Unit
                        line.startsWith("## ") -> {
                            HorizontalDivider(Modifier.padding(top = 6.dp))
                            Text(line.removePrefix("## "), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        else -> Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } })
}
