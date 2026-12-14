package com.michaelsam94.voiceflow.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.michaelsam94.voiceflow.ai.NanoCapabilityStatus
import com.michaelsam94.voiceflow.data.local.RouterSettings
import com.michaelsam94.voiceflow.data.local.RoutingMode
import com.michaelsam94.voiceflow.ui.components.RuledPaperCard
import com.michaelsam94.voiceflow.ui.theme.LocalInkVoiceColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    routerSettings: RouterSettings,
    nanoStatus: NanoCapabilityStatus,
    noteCount: Int,
    onSelectRoutingMode: (RoutingMode) -> Unit,
    onToggleOfflineSpeech: (Boolean) -> Unit,
    onSelectCurrency: (String) -> Unit,
    onRefreshNanoStatus: () -> Unit,
    onDownloadNano: () -> Unit,
    onExportMarkdown: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalInkVoiceColors.current
    val currencies = listOf("USD", "EUR", "GBP", "EGP", "AED", "SAR")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("AI Engine & Privacy", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "All notes & audio stay in local device storage",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            RuledPaperCard(accentBarColor = semantic.sageAccent) {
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
                            Icons.Filled.Memory,
                            contentDescription = null,
                            tint = semantic.sageAccent
                        )
                        Text("On-Device Gemini Nano (AICore)", style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(
                        onClick = onRefreshNanoStatus,
                        modifier = Modifier.testTag("refresh_nano_status_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh device capability")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                when (nanoStatus) {
                    NanoCapabilityStatus.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text("Checking AICore hardware support…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    NanoCapabilityStatus.Available -> {
                        Text(
                            "Ready on this device — zero data leaves your phone when local-first or strict offline is active.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.onSageContainer
                        )
                    }
                    NanoCapabilityStatus.Downloadable -> {
                        Text(
                            "Supported on this phone. Download Gemini Nano system weights once over Wi-Fi for offline structuring.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onDownloadNano,
                            modifier = Modifier.testTag("download_nano_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download Gemini Nano")
                        }
                    }
                    is NanoCapabilityStatus.Downloading -> {
                        val mb = nanoStatus.bytesDownloaded / (1024.0 * 1024.0)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = if (mb > 0.1) "Downloading Gemini Nano (${"%.1f".format(mb)} MB)…" else "Downloading Gemini Nano…",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    is NanoCapabilityStatus.Unavailable -> {
                        Text(
                            text = "${nanoStatus.reason} Smart Hybrid automatically routes to Firebase Gemini when online.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            RuledPaperCard {
                Text("HYBRID ROUTING MODE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(10.dp))

                RoutingMode.entries.forEach { mode ->
                    val selected = routerSettings.routingMode == mode
                    val modeIcon = when (mode) {
                        RoutingMode.HYBRID_LOCAL_FIRST -> Icons.Filled.Memory
                        RoutingMode.STRICT_ON_DEVICE -> Icons.Filled.Shield
                        RoutingMode.CLOUD_PREFERRED -> Icons.Filled.Cloud
                    }
                    Surface(
                        onClick = { onSelectRoutingMode(mode) },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else semantic.hairlineBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("routing_mode_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = { onSelectRoutingMode(mode) })
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(modeIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(mode.title, style = MaterialTheme.typography.titleSmall)
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            RuledPaperCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Prefer Offline Speech-to-Text", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Requests Android's on-device SpeechRecognizer pack when dictating.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = routerSettings.preferOfflineSpeech,
                        onCheckedChange = onToggleOfflineSpeech,
                        modifier = Modifier.testTag("prefer_offline_speech_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("DEFAULT EXPENSE CURRENCY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currencies.forEach { code ->
                        FilterChip(
                            selected = routerSettings.defaultCurrency == code,
                            onClick = { onSelectCurrency(code) },
                            label = { Text(code) },
                            modifier = Modifier.testTag("currency_chip_$code")
                        )
                    }
                }
            }
        }

        item {
            RuledPaperCard {
                Text("LOCAL DATA & EXPORT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "$noteCount voice note${if (noteCount == 1) "" else "s"} stored strictly on-device in Room.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        val markdown = onExportMarkdown()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "VoiceFlow Notebook Export")
                            putExtra(Intent.EXTRA_TEXT, markdown)
                        }
                        context.startActivity(Intent.createChooser(intent, "Export Notebook"))
                    },
                    enabled = noteCount > 0,
                    modifier = Modifier.testTag("export_notebook_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export All Notes as Markdown")
                }
            }
        }

        item {
            val uriHandler = LocalUriHandler.current
            RuledPaperCard {
                Text("ABOUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) },
                    modifier = Modifier.testTag("privacy_policy_button")
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Privacy Policy")
                }
            }
        }
    }
}

private const val PRIVACY_POLICY_URL = "https://michaelsam94.github.io/VoiceFlow/privacy-policy.html"
