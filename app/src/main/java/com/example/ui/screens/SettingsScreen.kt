package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.audio.formatFileSizeLabel
import com.example.data.AppCustomizationSettings
import com.example.data.AppLanguage
import com.example.data.DownloadedSurahRecord
import com.example.data.SakinahThemeMode
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalSakinahPalette
import com.example.ui.theme.LocalSakinahStrings
import com.example.ui.theme.paletteFor

@Composable
fun SettingsScreen(
    isAdmin: Boolean,
    activeTheme: SakinahThemeMode,
    activeLanguage: AppLanguage,
    offlineDownloads: List<DownloadedSurahRecord>,
    appCustomization: AppCustomizationSettings,
    onSelectTheme: (SakinahThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenOfflineLibrary: () -> Unit,
    onClearAllDownloads: () -> Unit,
    onSaveAppCustomization: (AppCustomizationSettings) -> Unit,
    onOpenAdminPortal: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    bottomContentPadding: Dp
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current
    val totalBytes = remember(offlineDownloads) { offlineDownloads.sumOf { it.fileSizeBytes } }

    fun launchExternalUri(uriString: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
            context.startActivity(intent)
        } catch (_: Exception) {
            onShowMessage("Could not open link: $uriString")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = palette.textPrimary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.settingsTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                    Text(
                        text = strings.settingsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // 1. User Theme Switcher
        item(key = "settings_themes") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.accent)
                    Text(strings.appearanceTheme, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }
                Spacer(Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SakinahThemeMode.entries.forEach { mode ->
                        val selected = mode == activeTheme
                        val previewPalette = remember(mode) { paletteFor(mode) }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) palette.accent.copy(alpha = 0.14f) else palette.glassSurfaceElevated.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.accent else palette.glassBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectTheme(mode) }
                                .testTag("theme_option_${mode.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Theme visual swatch
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(previewPalette.bgBottom)
                                        .border(1.5.dp, previewPalette.accent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(previewPalette.accent)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary
                                        )
                                        if (mode == SakinahThemeMode.MACOS_SMOKED_GLASS) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = palette.accent.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, palette.glassBorder)
                                            ) {
                                                Text(
                                                    text = "Default",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.accent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected theme",
                                        tint = palette.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Language Selector
        item(key = "settings_language") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = palette.accent)
                    Text(strings.languageSection, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = lang == activeLanguage
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLanguage(lang) },
                            label = {
                                Text(
                                    text = lang.nativeName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent.copy(alpha = 0.2f),
                                selectedLabelColor = palette.accent,
                                containerColor = palette.glassSurfaceElevated.copy(alpha = 0.5f),
                                labelColor = palette.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = palette.glassBorder,
                                selectedBorderColor = palette.accent.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("language_option_${lang.code}")
                        )
                    }
                }
            }
        }

        // 3. Offline Storage Manager
        item(key = "settings_offline_storage") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = palette.accent)
                    Text(strings.offlineStorageManager, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${offlineDownloads.size} ${strings.offlineSurahsStored} • ${formatFileSizeLabel(totalBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenOfflineLibrary,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_open_offline_button")
                    ) {
                        Text(strings.openOfflineLibrary)
                    }
                    if (offlineDownloads.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearAllDownloads,
                            border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.danger),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.clearAllDownloads)
                        }
                    }
                }
            }
        }

        // 4. Contact & Support Card (populated from Admin global settings)
        item(key = "settings_contact_support") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.accentSecondary)
                    Text(strings.contactSupportTitle, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                }

                if (appCustomization.aboutText.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = appCustomization.aboutText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (appCustomization.contactEmail.isNotBlank()) {
                    ContactInfoRow(
                        icon = Icons.Rounded.Email,
                        label = strings.emailLabel,
                        value = appCustomization.contactEmail,
                        accent = palette.accent,
                        onClick = { launchExternalUri("mailto:${appCustomization.contactEmail}") }
                    )
                }
                if (appCustomization.whatsapp.isNotBlank()) {
                    ContactInfoRow(
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        label = strings.whatsappLabel,
                        value = appCustomization.whatsapp,
                        accent = palette.accent,
                        onClick = {
                            val clean = appCustomization.whatsapp.trim()
                            val url = if (clean.startsWith("http")) clean else "https://wa.me/${clean.replace(Regex("[^0-9+]"), "")}"
                            launchExternalUri(url)
                        }
                    )
                }
                if (appCustomization.telegram.isNotBlank()) {
                    ContactInfoRow(
                        icon = Icons.AutoMirrored.Rounded.Send,
                        label = strings.telegramLabel,
                        value = appCustomization.telegram,
                        accent = palette.accent,
                        onClick = {
                            val clean = appCustomization.telegram.trim().removePrefix("@")
                            val url = if (clean.startsWith("http")) clean else "https://t.me/$clean"
                            launchExternalUri(url)
                        }
                    )
                }
                if (appCustomization.websiteUrl.isNotBlank()) {
                    ContactInfoRow(
                        icon = Icons.Rounded.Public,
                        label = strings.websiteLabel,
                        value = appCustomization.websiteUrl,
                        accent = palette.accent,
                        onClick = { launchExternalUri(appCustomization.websiteUrl.trim()) }
                    )
                }
                if (appCustomization.socialLink.isNotBlank()) {
                    ContactInfoRow(
                        icon = Icons.Rounded.Share,
                        label = strings.socialLabel,
                        value = appCustomization.socialLink,
                        accent = palette.accent,
                        onClick = { launchExternalUri(appCustomization.socialLink.trim()) }
                    )
                }
            }
        }

        // 5. Admin Customization Section (Synced live to Firestore + DataStore)
        if (isAdmin) {
            item(key = "settings_admin_customization") {
                AdminCustomizationPanel(
                    current = appCustomization,
                    onSave = onSaveAppCustomization,
                    onOpenAdminPortal = onOpenAdminPortal
                )
            }
        }
    }
}

@Composable
private fun ContactInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
        }
    }
}

@Composable
private fun AdminCustomizationPanel(
    current: AppCustomizationSettings,
    onSave: (AppCustomizationSettings) -> Unit,
    onOpenAdminPortal: () -> Unit
) {
    val palette = LocalSakinahPalette.current
    val strings = LocalSakinahStrings.current

    var contactEmail by remember { mutableStateOf(current.contactEmail) }
    var whatsapp by remember { mutableStateOf(current.whatsapp) }
    var telegram by remember { mutableStateOf(current.telegram) }
    var websiteUrl by remember { mutableStateOf(current.websiteUrl) }
    var socialLink by remember { mutableStateOf(current.socialLink) }
    var aboutText by remember { mutableStateOf(current.aboutText) }
    var appTitle by remember { mutableStateOf(current.customAppTitle) }
    var appSubtitle by remember { mutableStateOf(current.customAppSubtitle) }
    var defaultThemeId by remember { mutableStateOf(current.defaultThemeId) }
    var defaultLangCode by remember { mutableStateOf(current.defaultLanguageCode) }
    var autoPlayVideo by remember { mutableStateOf(current.autoPlayBackgroundVideo) }
    var showStories by remember { mutableStateOf(current.showStoriesSection) }
    var showHomeAmbient by remember { mutableStateOf(current.showAmbientMixerOnHome) }

    LaunchedEffect(current) {
        contactEmail = current.contactEmail
        whatsapp = current.whatsapp
        telegram = current.telegram
        websiteUrl = current.websiteUrl
        socialLink = current.socialLink
        aboutText = current.aboutText
        appTitle = current.customAppTitle
        appSubtitle = current.customAppSubtitle
        defaultThemeId = current.defaultThemeId
        defaultLangCode = current.defaultLanguageCode
        autoPlayVideo = current.autoPlayBackgroundVideo
        showStories = current.showStoriesSection
        showHomeAmbient = current.showAmbientMixerOnHome
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_admin_customization_panel"),
        borderColor = palette.accentSecondary.copy(alpha = 0.45f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = palette.accentSecondary)
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.adminCustomizationTitle, style = MaterialTheme.typography.titleLarge, color = palette.accentSecondary)
                Text(strings.adminCustomizationSubtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
        }

        Spacer(Modifier.height(12.dp))

        SettingsField(appTitle, { appTitle = it }, strings.appTitleLabel)
        Spacer(Modifier.height(8.dp))
        SettingsField(appSubtitle, { appSubtitle = it }, strings.appSubtitleLabel)
        Spacer(Modifier.height(8.dp))
        SettingsField(contactEmail, { contactEmail = it }, strings.emailLabel)
        Spacer(Modifier.height(8.dp))
        SettingsField(whatsapp, { whatsapp = it }, strings.whatsappLabel)
        Spacer(Modifier.height(8.dp))
        SettingsField(telegram, { telegram = it }, strings.telegramLabel)
        Spacer(Modifier.height(8.dp))
        SettingsField(websiteUrl, { websiteUrl = it }, strings.websiteLabel)
        Spacer(Modifier.height(8.dp))
        SettingsField(socialLink, { socialLink = it }, strings.socialLabel)
        Spacer(Modifier.height(8.dp))
        SettingsField(aboutText, { aboutText = it }, strings.aboutNotice, singleLine = false)

        Spacer(Modifier.height(12.dp))
        Text(strings.defaultThemeLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SakinahThemeMode.entries) { mode ->
                val selected = defaultThemeId.equals(mode.id, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { defaultThemeId = mode.id },
                    label = { Text(mode.label) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(strings.defaultLanguageLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { lang ->
                val selected = defaultLangCode.equals(lang.code, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { defaultLangCode = lang.code },
                    label = { Text(lang.nativeName) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = palette.glassBorder)
        Spacer(Modifier.height(6.dp))

        ToggleSettingRow(strings.autoPlayVideoToggle, autoPlayVideo) { autoPlayVideo = it }
        ToggleSettingRow(strings.showStoriesToggle, showStories) { showStories = it }
        ToggleSettingRow(strings.showHomeAmbientToggle, showHomeAmbient) { showHomeAmbient = it }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                onSave(
                    current.copy(
                        contactEmail = contactEmail,
                        whatsapp = whatsapp,
                        telegram = telegram,
                        websiteUrl = websiteUrl,
                        socialLink = socialLink,
                        aboutText = aboutText,
                        customAppTitle = appTitle,
                        customAppSubtitle = appSubtitle,
                        defaultThemeId = defaultThemeId,
                        defaultLanguageCode = defaultLangCode,
                        autoPlayBackgroundVideo = autoPlayVideo,
                        showStoriesSection = showStories,
                        showAmbientMixerOnHome = showHomeAmbient
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_admin_customization_button")
        ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.saveSettingsButton)
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenAdminPortal,
            border = BorderStroke(1.dp, palette.accentSecondary.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = palette.accentSecondary)
            Spacer(Modifier.width(6.dp))
            Text(strings.openAdminPortalButton, color = palette.textPrimary)
        }
    }
}

@Composable
private fun SettingsField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean = true
) {
    val palette = LocalSakinahPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = palette.glassSurfaceElevated.copy(alpha = 0.55f),
            unfocusedContainerColor = palette.glassSurfaceElevated.copy(alpha = 0.4f),
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.glassBorder,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ToggleSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalSakinahPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            )
        )
    }
}
