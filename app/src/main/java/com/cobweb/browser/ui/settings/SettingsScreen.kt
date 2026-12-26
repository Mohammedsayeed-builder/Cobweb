@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobweb.browser.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.BuildConfig
import com.cobweb.browser.backup.LocalBackupManager
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.prefs.BrowserPreferences
import com.cobweb.browser.search.OmniboxCommands
import com.cobweb.browser.search.SearchEngines
import com.cobweb.browser.ui.components.WebLogo
import com.cobweb.browser.ui.theme.CardShape
import com.cobweb.browser.ui.theme.ChipShape
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.SheetTopShape
import com.cobweb.browser.ui.theme.cobwebPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    state: UiState,
    viewModel: BrowserViewModel,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onPickSyncFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val prefs = state.prefs
    var confirmReset by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(SheetTopShape)
            .background(colors.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.setSheet(SheetState.None) }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Close settings", tint = colors.textPrimary)
                }
                Text(
                    "Settings",
                    style = CobwebText.displayTitle,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                WebLogo(modifier = Modifier.size(24.dp).padding(end = 8.dp), tint = colors.textMuted, contentDescription = null)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(560.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)
            ) {
                item(key = "settings-search", contentType = "settings-section") {
                    SettingsSection("Search & omnibox") {
                        OptionsRow(
                            title = "Search engine",
                            options = SearchEngines.entries.map { it.first to it.second },
                            selected = prefs.searchEngine,
                            onSelect = { key -> viewModel.updatePrefs { it.copy(searchEngine = key) } }
                        )
                        if (prefs.searchEngine == SearchEngines.CUSTOM) {
                            DividerRow()
                            TextFieldRow(
                                value = prefs.customSearchTemplate,
                                placeholder = "https://example.com/search?q=%s",
                                label = "Custom search URL (use %s for the query)",
                                onValueChange = { value -> viewModel.updatePrefs { it.copy(customSearchTemplate = value) } }
                            )
                        }
                        DividerRow()
                        SwitchRow(
                            title = "Search suggestions",
                            subtitle = "Off by default · never sent from Private tabs",
                            checked = prefs.suggestionsEnabled
                        ) { enabled -> viewModel.updatePrefs { it.copy(suggestionsEnabled = enabled) } }
                        DividerRow()
                        InfoRow(
                            title = "Address bar commands",
                            subtitle = "/private · /reader · /hide · /history · /bookmarks · /downloads · /settings · /clear"
                        )
                    }
                }

                item(key = "settings-privacy", contentType = "settings-section") {
                    SettingsSection("Privacy & security") {
                        SwitchRow(
                            title = "Shield (ads & trackers)",
                            subtitle = "On by default · configurable per site",
                            checked = prefs.shieldDefault
                        ) { enabled -> viewModel.updatePrefs { it.copy(shieldDefault = enabled) } }
                        DividerRow()
                        SwitchRow(
                            title = "Block third-party cookies",
                            subtitle = "Cookies for unrelated domains are blocked",
                            checked = prefs.blockThirdPartyCookies
                        ) { enabled -> viewModel.updatePrefs { it.copy(blockThirdPartyCookies = enabled) } }
                        DividerRow()
                        ActionRow(
                            title = "Update Shield filter list",
                            subtitle = when {
                                prefs.shieldLastUpdated > 0L ->
                                    "Last updated ${formatDate(prefs.shieldLastUpdated)} · HTTPS"
                                else -> "Uses bundled list until updated · HTTPS"
                            }
                        ) { viewModel.updateShieldFilters() }
                        DividerRow()
                        TextFieldRow(
                            value = prefs.shieldFilterUrl,
                            placeholder = "https://…/blocklist.txt",
                            label = "Filter list URL (HTTPS only)",
                            onValueChange = { value -> viewModel.updatePrefs { it.copy(shieldFilterUrl = value) } }
                        )
                        DividerRow()
                        SwitchRow(
                            title = "Private tab screenshot protection",
                            subtitle = "Hide recents preview while a private tab is active",
                            checked = prefs.privateScreenshotProtection
                        ) { enabled -> viewModel.updatePrefs { it.copy(privateScreenshotProtection = enabled) } }
                        DividerRow()
                        InfoRow(
                            title = "Private browsing",
                            subtitle = "Memory-only tabs · never saved to history, favicons, thumbnails or backups"
                        )
                        DividerRow()
                        InfoRow(
                            title = "HTTPS-first",
                            subtitle = "Always on · HTTP pages ask before leaving Cobweb"
                        )
                        DividerRow()
                        ActionRow(
                            title = "App permissions",
                            subtitle = "Camera, microphone and location · asked only when a site requests them"
                        ) { viewModel.setSheet(SheetState.SiteCard) }
                        DividerRow()
                        ActionRow(title = "Clear browsing history", destructive = true) { viewModel.clearHistory() }
                        DividerRow()
                        ActionRow(title = "Clear private session data", destructive = true) { viewModel.clearPrivateData() }
                    }
                }

                item(key = "settings-appearance", contentType = "settings-section") {
                    SettingsSection("Appearance & accessibility") {
                        OptionsRow(
                            title = "Theme",
                            options = listOf("System" to "system", "Light" to "light", "Dark" to "dark"),
                            selected = prefs.themeMode,
                            onSelect = { key -> viewModel.updatePrefs { it.copy(themeMode = key) } }
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            DividerRow()
                            SwitchRow(
                                title = "Dynamic color (Material You)",
                                subtitle = "Match wallpaper colors · normal tabs only",
                                checked = prefs.dynamicColor
                            ) { enabled -> viewModel.updatePrefs { it.copy(dynamicColor = enabled) } }
                        }
                        DividerRow()
                        SwitchRow(
                            title = "Reduce motion",
                            subtitle = "Minimize transitions and delays",
                            checked = prefs.reduceMotion
                        ) { enabled -> viewModel.updatePrefs { it.copy(reduceMotion = enabled) } }
                        DividerRow()
                        SwitchRow(
                            title = "Darken light pages",
                            subtitle = "Algorithmic darkening in dark mode",
                            checked = prefs.darkenPages
                        ) { enabled -> viewModel.updatePrefs { it.copy(darkenPages = enabled) } }
                        DividerRow()
                        OptionsRow(
                            title = "New tab backdrop",
                            options = listOf("Solid" to "solid", "Gradient" to "gradient", "Mural" to "mural"),
                            selected = prefs.newTabBackdrop,
                            onSelect = { key -> viewModel.updatePrefs { it.copy(newTabBackdrop = key) } }
                        )
                    }
                }

                item(key = "settings-tabs", contentType = "settings-section") {
                    SettingsSection("Tabs & browsing") {
                        OptionsRow(
                            title = "Sleeping tab timeout",
                            options = listOf("5 min" to "5", "15 min" to "15", "30 min" to "30", "60 min" to "60", "Never" to "0"),
                            selected = prefs.sleepingTimeoutMinutes.toString(),
                            onSelect = { key -> viewModel.updatePrefs { it.copy(sleepingTimeoutMinutes = key.toIntOrNull() ?: 30) } }
                        )
                        DividerRow()
                        OptionsRow(
                            title = "Archive idle tabs after",
                            options = listOf("Never" to "0", "1 day" to "1", "7 days" to "7", "30 days" to "30"),
                            selected = prefs.autoCloseDays.toString(),
                            onSelect = { key -> viewModel.updatePrefs { it.copy(autoCloseDays = key.toIntOrNull() ?: 7) } }
                        )
                        DividerRow()
                        InfoRow(
                            title = "Archived Tabs",
                            subtitle = "Kept in History for 30 days instead of being closed"
                        )
                        DividerRow()
                        OptionsRow(
                            title = "Tab switcher style",
                            options = listOf("Grid" to "grid", "Compact List" to "list"),
                            selected = prefs.tabViewMode,
                            onSelect = { key -> viewModel.updatePrefs { it.copy(tabViewMode = key) } }
                        )
                        DividerRow()
                        ActionRow(title = "Manage Spaces") { viewModel.setSheet(SheetState.Spaces) }
                        DividerRow()
                        SwitchRow(
                            title = "Pull to refresh",
                            subtitle = "Only at the very top of a page",
                            checked = prefs.pullToRefresh
                        ) { enabled -> viewModel.updatePrefs { it.copy(pullToRefresh = enabled) } }
                        DividerRow()
                        SwitchRow(
                            title = "Auto picture-in-picture",
                            subtitle = "When leaving a tab or app with video playing",
                            checked = prefs.autoPip
                        ) { enabled -> viewModel.updatePrefs { it.copy(autoPip = enabled) } }
                    }
                }

                item(key = "settings-downloads", contentType = "settings-section") {
                    SettingsSection("Downloads & offline") {
                        OptionsRow(
                            title = "Download location",
                            options = listOf("Downloads/Cobweb" to "downloads", "App storage" to "app"),
                            selected = prefs.downloadLocation,
                            onSelect = { key -> viewModel.updatePrefs { it.copy(downloadLocation = key) } }
                        )
                        DividerRow()
                        ActionRow(
                            title = "Open downloads",
                            subtitle = "Progress, pause, retry and open finished files"
                        ) {
                            viewModel.refreshDownloads()
                            viewModel.setSheet(SheetState.Downloads)
                        }
                        DividerRow()
                        InfoRow(
                            title = "Saved pages",
                            subtitle = "Save a page offline from the menu · kept locally on this device"
                        )
                    }
                }

                item(key = "settings-data", contentType = "settings-section") {
                    SettingsSection("Data, backup & restore") {
                        ActionRow(
                            title = "Export backup",
                            subtitle = "Versioned JSON with spaces, tabs, bookmarks, site settings, rules and preferences"
                        ) { onExport() }
                        DividerRow()
                        ActionRow(title = "Import backup", subtitle = "Never includes private tabs or history") { onImport() }
                        DividerRow()
                        ActionRow(
                            title = "Folder sync",
                            subtitle = "Sync backup JSON to a chosen folder · ${LocalBackupManager.syncFolderLabel(prefs.syncFolderUri)}"
                        ) { onPickSyncFolder() }
                        DividerRow()
                        ActionRow(
                            title = "Sync now",
                            subtitle = if (prefs.lastSyncAt > 0L) "Last synced ${formatDate(prefs.lastSyncAt)}" else "Not synced yet"
                        ) { viewModel.syncToFolder(showToast = true) }
                        DividerRow()
                        ActionRow(title = "Restore from folder", subtitle = "Import cobweb-backup.json from the sync folder") {
                            viewModel.restoreFromSyncFolder()
                        }
                        DividerRow()
                        ActionRow(
                            title = "Reset settings to defaults",
                            subtitle = "Keeps Spaces, tabs, sync folder and Shield cache",
                            destructive = true
                        ) { confirmReset = true }
                    }
                }

                item(key = "settings-about", contentType = "settings-section") {
                    SettingsSection("About") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WebLogo(modifier = Modifier.size(36.dp), tint = colors.textPrimary, contentDescription = "Cobweb")
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Cobweb 🕸️", style = CobwebText.pageTitle, color = colors.textPrimary)
                                Text(
                                    "Version ${BuildConfig.VERSION_NAME} · Native Android WebView",
                                    style = CobwebText.rowSubtitle,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        DividerRow()
                        InfoRow(
                            title = "Local-first by design",
                            subtitle = "No analytics, no telemetry, no accounts. Data stays on this device unless you export it."
                        )
                        DividerRow()
                        InfoRow(
                            title = "Open source",
                            subtitle = "MIT License · Includes Readability.js (Apache 2.0) and ideas adapted from Search (MIT)."
                        )
                    }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = colors.surface,
            title = { Text("Reset settings to defaults?", style = CobwebText.pageTitle, color = colors.textPrimary) },
            text = {
                Text(
                    "Browsing preferences return to their defaults. Spaces, tabs, bookmarks, sync folder and Shield filter cache are kept.",
                    style = CobwebText.rowSubtitle,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    viewModel.resetPreferences()
                }) {
                    Text("Reset", color = colors.danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val colors = cobwebPalette
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Text(
            text = title.uppercase(),
            style = CobwebText.sectionLabel,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(colors.surface)
                .border(1.dp, colors.hairline, CardShape)
        ) {
            content()
        }
    }
}

@Composable
private fun DividerRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(1.dp)
            .background(cobwebPalette.hairline)
    )
}

@Composable
private fun RowShell(
    title: String,
    subtitle: String? = null,
    destructive: Boolean = false,
    trailing: @Composable () -> Unit,
    onClick: (() -> Unit)? = null
) {
    val colors = cobwebPalette
    val base = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
    Row(
        modifier = (if (onClick != null) base.combinedClickable(onClick = onClick) else base)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                title,
                style = CobwebText.rowTitle,
                color = if (destructive) colors.danger else colors.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = CobwebText.rowSubtitle, color = colors.textSecondary)
            }
        }
        trailing()
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    RowShell(title, subtitle, trailing = {
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }, onClick = { onCheckedChange(!checked) })
}

@Composable
private fun ActionRow(title: String, subtitle: String? = null, destructive: Boolean = false, onClick: () -> Unit) {
    val colors = cobwebPalette
    RowShell(title, subtitle, destructive = destructive, trailing = {
        Text("›", fontSize = 20.sp, color = colors.textMuted)
    }, onClick = onClick)
}

@Composable
private fun InfoRow(title: String, subtitle: String) {
    RowShell(title, subtitle, trailing = {})
}

@Composable
private fun OptionsRow(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = cobwebPalette
    val selectedLabel = options.firstOrNull { it.second == selected }?.first ?: options.firstOrNull()?.first ?: selected
    Column {
        RowShell(title, trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    selectedLabel,
                    style = CobwebText.rowSubtitle,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(96.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
                Spacer(Modifier.width(6.dp))
                Text(if (expanded) "⌃" else "⌄", fontSize = 14.sp, color = colors.textMuted)
            }
        }, onClick = { expanded = !expanded })
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                    .clip(ChipShape)
                    .background(colors.surfaceElevated)
                    .padding(4.dp)
            ) {
                options.forEach { (label, key) ->
                    val isSelected = key == selected
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) colors.surface else colors.surfaceElevated)
                            .combinedClickable {
                                onSelect(key)
                                expanded = false
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            label,
                            style = CobwebText.rowTitle,
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TextFieldRow(
    value: String,
    placeholder: String,
    label: String,
    onValueChange: (String) -> Unit
) {
    val colors = cobwebPalette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(label, style = CobwebText.rowSubtitle, color = colors.textSecondary)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(ChipShape)
                .background(colors.surfaceElevated)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (value.isEmpty()) Text(placeholder, fontSize = 13.sp, color = colors.textMuted)
                    inner()
                }
            )
        }
    }
}
