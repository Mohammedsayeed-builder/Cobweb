package com.cobweb.browser.ui.settings

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.prefs.BrowserPreferences
import com.cobweb.browser.search.SearchEngines
import com.cobweb.browser.ui.components.WebLogo
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.SheetTopShape
import com.cobweb.browser.ui.theme.tintAccent

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    state: UiState,
    viewModel: BrowserViewModel,
    onExport: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val prefs = state.prefs
    var section by remember { mutableStateOf("General") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(SheetTopShape)
            .background(colors.canvas)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.setSheet(SheetState.None) }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            WebLogo(modifier = Modifier.size(24.dp), tint = colors.textPrimary, contentDescription = "Cobweb")
            Spacer(Modifier.width(8.dp))
            Text("Cobweb Settings", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScrollRow()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("General", "Privacy", "Appearance", "Advanced").forEach { tab ->
                Text(
                    tab, fontSize = 13.sp,
                    color = if (section == tab) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                        .background(if (section == tab) colors.surfaceElevated else Color.Transparent)
                        .combinedClickable { section = tab }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
        HorizontalDivider(color = colors.hairline)

        LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            when (section) {
                "General" -> {
                    item {
                        SectionTitle("Browsing")
                        OptionsRow("Default Search Engine", SearchEngines.entries.map { it.first }.toTypedArray(),
                            SearchEngines.entries.firstOrNull { it.second == prefs.searchEngine }?.first ?: "DuckDuckGo") { chosen ->
                            val key = SearchEngines.entries.first { it.first == chosen }.second
                            viewModel.updatePrefs { it.copy(searchEngine = key) }
                        }
                        if (prefs.searchEngine == SearchEngines.CUSTOM) {
                            androidx.compose.material3.OutlinedTextField(
                                value = prefs.customSearchTemplate,
                                onValueChange = { value -> viewModel.updatePrefs { it.copy(customSearchTemplate = value) } },
                                label = { Text("Custom search URL (use %s for query)", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                            )
                        }
                        SwitchRow("Search Suggestions", "Off by default · private queries are never sent",
                            prefs.suggestionsEnabled) { viewModel.updatePrefs { p -> p.copy(suggestionsEnabled = it) } }
                        SwitchRow("HTTPS-First", "Upgrade typed addresses to HTTPS",
                            prefs.httpsFirst) { viewModel.updatePrefs { p -> p.copy(httpsFirst = it) } }
                        OptionsRow("Sleeping Tab Timeout", arrayOf("5 min", "15 min", "30 min", "60 min", "Never"),
                            when (prefs.sleepingTimeoutMinutes) { 5 -> "5 min"; 15 -> "15 min"; 60 -> "60 min"; 0 -> "Never"; else -> "30 min" }) { chosen ->
                            val minutes = when (chosen) { "5 min" -> 5; "15 min" -> 15; "60 min" -> 60; "Never" -> 0; else -> 30 }
                            viewModel.updatePrefs { it.copy(sleepingTimeoutMinutes = minutes) }
                        }
                        OptionsRow("Auto-Close Inactive Tabs", arrayOf("Never", "1 day", "7 days", "30 days"),
                            when (prefs.autoCloseDays) { 1 -> "1 day"; 7 -> "7 days"; 30 -> "30 days"; else -> "Never" }) { chosen ->
                            val days = when (chosen) { "1 day" -> 1; "7 days" -> 7; "30 days" -> 30; else -> 0 }
                            viewModel.updatePrefs { it.copy(autoCloseDays = days) }
                        }
                    }
                }
                "Privacy" -> {
                    item {
                        SectionTitle("Privacy & Shield")
                        SwitchRow("Shield (Ads & Trackers)", "On by default, configurable per site",
                            prefs.shieldDefault) { viewModel.updatePrefs { p -> p.copy(shieldDefault = it) } }
                        SwitchRow("Private Tab Screenshot Protection", "Hide recents preview when a private tab is active",
                            prefs.privateScreenshotProtection) { viewModel.updatePrefs { p -> p.copy(privateScreenshotProtection = it) } }
                        Text(
                            "WebView private profile (MULTI_PROFILE): ${if (viewModel.supportsMultiProfile()) "supported" else "unavailable — best-effort isolation"}",
                            fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.padding(vertical = 12.dp)
                        )
                        ActionRow("Clear Browsing History") { viewModel.clearHistory() }
                        ActionRow("Clear Private Session Data") { viewModel.clearPrivateData() }
                    }
                }
                "Appearance" -> {
                    item {
                        SectionTitle("Appearance")
                        OptionsRow("Theme", arrayOf("System", "Light", "Dark"),
                            prefs.themeMode.replaceFirstChar { it.uppercase() }) { chosen ->
                            viewModel.updatePrefs { it.copy(themeMode = chosen.lowercase()) }
                        }
                        SwitchRow("Darken Light Pages", "Algorithmic darkening in dark mode",
                            prefs.darkenPages) { viewModel.updatePrefs { p -> p.copy(darkenPages = it) } }
                        OptionsRow("Tab Switcher Style", arrayOf("Grid", "Large Cards"),
                            if (prefs.tabViewMode == "grid") "Grid" else "Large Cards") { chosen ->
                            viewModel.updatePrefs { it.copy(tabViewMode = if (chosen == "Grid") "grid" else "cards") }
                        }
                        OptionsRow("New Tab Backdrop", arrayOf("Solid", "Gradient"),
                            prefs.newTabBackdrop.replaceFirstChar { it.uppercase() }) { chosen ->
                            viewModel.updatePrefs { it.copy(newTabBackdrop = chosen.lowercase()) }
                        }
                    }
                }
                "Advanced" -> {
                    item {
                        SectionTitle("Spaces & Data")
                        ActionRow("Manage Spaces") { viewModel.setSheet(SheetState.Spaces) }
                        ActionRow("Export Local Backup (JSON)", onExport)
                        ActionRow("Import Local Backup (JSON)", onImport)
                        Spacer(Modifier.height(24.dp))
                        HorizontalDivider(color = colors.hairline)
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WebLogo(modifier = Modifier.size(44.dp), tint = colors.textPrimary, contentDescription = "Cobweb")
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Cobweb 🕸️", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                Text("Version 1.0.0 · Native Android WebView", fontSize = 12.sp, color = colors.textSecondary)
                            }
                        }
                        Text(
                            "No analytics, no telemetry, no accounts. Data stays on this device. " +
                                "Includes Readability.js (Apache 2.0) and ideas adapted from Search (MIT).",
                            fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Modifier.horizontalScrollRow(): Modifier = this.then(
    horizontalScroll(rememberScrollState())
)

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        color = cobwebPalette.textSecondary,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowShell(title: String, subtitle: String? = null, trailing: @Composable () -> Unit, onClick: () -> Unit = {}) {
    val colors = cobwebPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (subtitle == null) 56.dp else 68.dp)
            .combinedClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = colors.textPrimary)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
        }
        trailing()
    }
    HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    RowShell(title, subtitle, { Switch(checked = checked, onCheckedChange = onChange) }, { onChange(!checked) })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionRow(title: String, onClick: () -> Unit) {
    val colors = cobwebPalette
    RowShell(title, null, {
        Text("›", fontSize = 20.sp, color = colors.textSecondary)
    }, onClick)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OptionsRow(title: String, options: Array<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val colors = cobwebPalette
    Column {
        RowShell(title, null, {
            Text(selected, fontSize = 13.sp, color = colors.textSecondary)
        }) { expanded = !expanded }
        if (expanded) {
            options.forEach { option ->
                Text(
                    option,
                    fontSize = 14.sp,
                    color = if (option == selected) SpaceAccents.color(SpaceAccents.OCEAN) else colors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceElevated)
                        .combinedClickable { onSelect(option); expanded = false }
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                )
            }
        }
    }
}
