package com.example.ui.screens

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.findActivity
import com.example.domain.AudiencePresentation
import com.example.ui.components.PublicWinnersShowcase
import com.example.ui.components.TaraqqubTactileButton
import com.example.ui.theme.CamelGold
import com.example.ui.theme.LogoRibbonStageBackdrop
import com.example.ui.theme.NightBorder
import com.example.ui.theme.NightCopper
import com.example.ui.theme.NightInk
import com.example.ui.theme.NightInkMuted
import com.example.ui.theme.NightPrimary
import com.example.ui.theme.NightSurface
import com.example.ui.theme.OchreWarning
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.ReadexProFont
import com.example.ui.theme.StageDeepBottom
import com.example.ui.theme.StageDeepMid
import com.example.ui.theme.StageDeepTop
import java.io.File

/**
 * Dedicated broadcast-safe audience scoreboard screen.
 * Consumes ONLY AudiencePresentation so answers, emails, raw comments, and keys never appear here.
 */
@Composable
fun BroadcastAudienceScreen(
    presentation: AudiencePresentation,
    showAvatars: Boolean,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val backgroundFile = remember(presentation.backgroundPath) {
        presentation.backgroundPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.isFile }
    }
    val logoFile = remember(presentation.logoPath) {
        presentation.logoPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.isFile }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(StageDeepTop, StageDeepMid, StageDeepBottom)))
            .testTag("broadcast_audience_screen")
    ) {
        if (backgroundFile != null) {
            AsyncImage(
                model = backgroundFile,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = presentation.backgroundDim.coerceIn(0.25f, 0.90f)))
            )
        } else {
            LogoRibbonStageBackdrop(
                accentColor = CamelGold,
                lineColor = NightInk,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Brand & Exit Bar
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NightSurface.copy(alpha = 0.85f))
                        .border(1.4.dp, CamelGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (logoFile != null) {
                        AsyncImage(
                            model = logoFile,
                            contentDescription = presentation.brandName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.taraqqub_icon_fg),
                            contentDescription = presentation.brandName,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = presentation.brandName,
                        style = MaterialTheme.typography.titleLarge,
                        color = NightInk,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (presentation.roundCounter.isNotBlank()) {
                            "${presentation.roundLabel} • ${presentation.roundCounter}"
                        } else {
                            presentation.roundLabel
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NightInkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = NightSurface.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, NightBorder)
                ) {
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("audience_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "العودة للوحة المضيف",
                            tint = NightInk
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Status Strip (clearly indicates Simulation mode when active)
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        presentation.isRunning -> NightPrimary.copy(alpha = 0.22f)
                        presentation.isSaving -> NightCopper.copy(alpha = 0.22f)
                        else -> NightSurface.copy(alpha = 0.78f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            presentation.isRunning -> NightPrimary.copy(alpha = 0.65f)
                            presentation.isSaving -> NightCopper.copy(alpha = 0.65f)
                            else -> NightBorder
                        }
                    )
                ) {
                    Text(
                        text = presentation.statusLabel,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = NightInk,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (presentation.isSimulation) {
                    Surface(
                        shape = CircleShape,
                        color = OchreWarning.copy(alpha = 0.26f),
                        border = BorderStroke(1.dp, OchreWarning.copy(alpha = 0.78f))
                    ) {
                        Text(
                            text = "محاكاة",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFD88A),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                if (presentation.winnerLimit > 0) {
                    Surface(
                        shape = CircleShape,
                        color = NightSurface.copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, NightBorder)
                    ) {
                        Text(
                            text = "${presentation.winners.size}/${presentation.winnerLimit}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (presentation.winnerLimitReached) CamelGold else NightInk,
                            fontFamily = ReadexProFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Main Public Winners Area
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PublicWinnersShowcase(
                    winners = presentation.winners,
                    displayMode = presentation.effectiveMode,
                    showAvatars = showAvatars,
                    onDarkStage = true
                )
                Spacer(Modifier.height(8.dp))
            }

            // Minimal Live Control Dock
            Surface(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = NightSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, NightBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (presentation.canStart) {
                        TaraqqubTactileButton(
                            text = if (presentation.roundStarted) "استئناف" else "بدء الجولة",
                            onClick = onStart,
                            leadingIcon = Icons.Filled.PlayArrow,
                            containerColor = PalmEmerald,
                            contentColor = OnEmerald,
                            height = 50.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audience_start_button")
                        )
                    }
                    if (presentation.canFinish) {
                        TaraqqubTactileButton(
                            text = "إنهاء",
                            onClick = onFinish,
                            leadingIcon = Icons.Filled.CheckCircle,
                            containerColor = CamelGold,
                            contentColor = OnEmerald,
                            height = 50.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audience_finish_button")
                        )
                    }
                    if (presentation.canNext) {
                        TaraqqubTactileButton(
                            text = "التالي",
                            onClick = onNext,
                            leadingIcon = Icons.Filled.SkipNext,
                            containerColor = NightPrimary.copy(alpha = 0.24f),
                            contentColor = NightInk,
                            borderColor = NightPrimary.copy(alpha = 0.55f),
                            height = 50.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("audience_next_button")
                        )
                    }
                    if (!presentation.canStart && !presentation.canFinish && !presentation.canNext) {
                        Text(
                            text = if (presentation.isSaving) "جارٍ حفظ النتائج..." else "تحكّم بالبث من لوحة المضيف",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NightInkMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
