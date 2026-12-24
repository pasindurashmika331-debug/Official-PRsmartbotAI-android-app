package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.PolicyDocType
import com.example.data.ResponseLength
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    activeDoc: PolicyDocType?,
    onOpenDoc: (PolicyDocType?) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onResponseLengthChange: (ResponseLength) -> Unit,
    onAutoSaveChange: (Boolean) -> Unit,
    onBuildExportText: suspend () -> String,
    onClearAllHistory: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (activeDoc != null) {
        BackHandler { onOpenDoc(null) }
        PolicyDocView(
            docType = activeDoc,
            onBack = { onOpenDoc(null) },
            modifier = modifier,
        )
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                BotAvatarImage(sizeDp = 56, cornerDp = 14)
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Version 1.0 • Created By Pasindu Rashmika",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Appearance & AI preferences
        item {
            SectionCard(title = "Appearance & AI") {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThemeMode.entries) { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Preferred Language",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AppLanguage.entries) { lang ->
                        FilterChip(
                            selected = preferences.language == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(lang.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Response Style",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ResponseLength.entries) { len ->
                        FilterChip(
                            selected = preferences.responseLength == len,
                            onClick = { onResponseLengthChange(len) },
                            label = { Text(len.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Save chat history locally",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Stored privately on this device using SQLite",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = preferences.autoSaveHistory,
                        onCheckedChange = onAutoSaveChange,
                        modifier = Modifier.testTag("autosave_switch"),
                    )
                }
            }
        }

        // Data Controls
        item {
            SectionCard(title = "Your Data") {
                SettingsRow(
                    icon = Icons.Rounded.FileDownload,
                    title = "Export all chats",
                    subtitle = "Share your local history as plain text",
                    onClick = {
                        scope.launch {
                            val export = onBuildExportText()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "PR Smartbot AI Chat Export")
                                putExtra(Intent.EXTRA_TEXT, export)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export chats"))
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "Clear all local data",
                    subtitle = "Permanently delete saved chats from this device",
                    isDestructive = true,
                    onClick = { showClearDialog = true },
                )
            }
        }

        // Store Compliance & Legal
        item {
            SectionCard(title = "Privacy, Safety & Legal") {
                SettingsRow(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "Privacy Policy",
                    subtitle = "Permissions, data handling & retention",
                    onClick = { onOpenDoc(PolicyDocType.PRIVACY) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(
                    icon = Icons.Rounded.Shield,
                    title = "AI Safety & Content Notice",
                    subtitle = "Responsible AI guidelines & reporting",
                    onClick = { onOpenDoc(PolicyDocType.SAFETY) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(
                    icon = Icons.Rounded.Gavel,
                    title = "Terms of Use",
                    subtitle = "Acceptable use & disclaimers",
                    onClick = { onOpenDoc(PolicyDocType.TERMS) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(
                    icon = Icons.Rounded.Info,
                    title = "About PR Smartbot AI",
                    subtitle = "App info & store compliance checklist",
                    onClick = { onOpenDoc(PolicyDocType.ABOUT) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(
                    icon = Icons.Rounded.Email,
                    title = "Send feedback",
                    subtitle = "Contact support or report an issue",
                    onClick = {
                        val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:support@smartbot-ai.app")
                            putExtra(Intent.EXTRA_SUBJECT, "PR Smartbot AI Feedback (v1.0)")
                        }
                        runCatching { context.startActivity(mailIntent) }.onFailure {
                            onNotify("No email app found on this device.")
                        }
                    },
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.clear_history_title)) },
            text = { Text(stringResource(R.string.clear_history_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllHistory()
                        showClearDialog = false
                    },
                ) {
                    Text("Delete All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (isDestructive) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PolicyDocView(
    docType: PolicyDocType,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sections = remember(docType) {
        when (docType) {
            PolicyDocType.PRIVACY -> listOf(
                "Overview" to "PR Smartbot AI respects your privacy. No account registration is required to use chat or AI productivity tools.",
                "Minimal Permissions" to "PR Smartbot AI requests only INTERNET and ACCESS_NETWORK_STATE install-time permissions. Photos are selected via the zero-permission Android Photo Picker, and voice input uses the system speech recognition sheet with zero microphone permissions declared.",
                "AI Processing" to "Prompts and any photos you voluntarily attach are transmitted over encrypted HTTPS to Google Firebase AI Logic (Gemini) solely to generate your requested response. Protected with Firebase App Check attestation.",
                "Local Storage & Deletion" to "Your chat history is stored locally on your device using Android Room (SQLite). You may disable auto-save, export chats as text, or permanently delete all local history anytime in Settings.",
                "Children's Privacy" to "PR Smartbot AI is intended for general audiences (13+). We do not knowingly collect personal information from children.",
            )
            PolicyDocType.SAFETY -> listOf(
                "AI-Generated Content Notice" to "All replies in PR Smartbot AI are generated by artificial intelligence. Responses may occasionally be inaccurate, incomplete, or outdated. Always double-check medical, legal, financial, or safety-critical facts.",
                "Content Moderation & Safety" to "PR Smartbot AI applies model safety guardrails to refuse harmful, illegal, abusive, or deceptive requests.",
                "Reporting Unsafe Output" to "Every AI message includes a Flag/Report icon. Tapping it records your flag locally and lets you report problematic outputs.",
            )
            PolicyDocType.TERMS -> listOf(
                "Acceptance" to "By using PR Smartbot AI, you agree to use the app lawfully and responsibly.",
                "Acceptable Use" to "Do not submit illegal content, hate speech, harassment, malware, or sensitive personal identifiers (passwords, bank PINs, national IDs).",
                "No Warranty" to "PR Smartbot AI is provided \"as is\" without warranties of uninterrupted availability or factual perfection.",
            )
            PolicyDocType.ABOUT -> listOf(
                "PR Smartbot AI" to "PR Smartbot AI Created By Pasindu Rashmika\nOwner, Creator & Developer: Pasindu Rashmika\nAI Model: PR Smartbot AI model\nVersion 1.0 • Native Kotlin & Jetpack Compose Android application.\nPackage: com.aistudio.smartbotai.krtvqp",
                "Store Policy Ready" to "• Minimal permissions (Internet & Network State only)\n• Zero storage, camera, mic, or location permissions\n• HTTPS-only network configuration (cleartext disabled)\n• No dynamic code loading\n• Built-in Privacy Policy, Terms & AI content reporting\n• Full user control to export and delete local data",
                "Ownership" to "All app rights, branding, and design belong to Pasindu Rashmika.",
            )
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("policy_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Settings",
                )
            }
            Text(
                text = docType.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(sections) { (heading, body) ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
