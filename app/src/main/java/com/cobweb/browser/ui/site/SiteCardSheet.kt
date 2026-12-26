@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobweb.browser.ui.site

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.components.AppPermissionsList
import com.cobweb.browser.ui.components.LetterBadge
import com.cobweb.browser.ui.theme.CardShape
import com.cobweb.browser.ui.theme.ChipShape
import com.cobweb.browser.ui.theme.CobwebColors
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.cobwebPalette
import com.cobweb.browser.ui.theme.tintAccent

@Composable
fun SiteCardSheet(
    state: UiState,
    viewModel: BrowserViewModel,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val tab = state.activeTab()
    val host = state.siteSettings.host.ifBlank { UrlClassifier.displayDomain(tab?.url.orEmpty()) }
    val accent = state.spaces.firstOrNull { it.id == state.activeSpaceId }?.colorHex ?: SpaceAccents.GRAPHITE
    val settings = state.siteSettings
    val isPrivate = tab?.isPrivate == true
    val bookmarked = state.bookmarks.any { it.url == tab?.url && tab.url.isNotBlank() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 680.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isPrivate) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.privateBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = colors.privateAccent, modifier = Modifier.size(20.dp))
                }
            } else {
                LetterBadge(host.ifBlank { "?" }, accent, colors.surface, size = 44.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    host.ifBlank { "This page" },
                    style = CobwebText.pageTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                ConnectionPill(secure = state.secure, privateTab = isPrivate)
            }
        }
        Spacer(Modifier.height(14.dp))

        // 4-item ActionChip row: Reload · Bookmark · Desktop · Share
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionChip(
                icon = Icons.Default.Refresh,
                label = "Reload",
                active = false,
                modifier = Modifier.weight(1f)
            ) { viewModel.reload() }
            ActionChip(
                icon = if (bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                label = "Bookmark",
                active = bookmarked,
                modifier = Modifier.weight(1f)
            ) { viewModel.toggleBookmark() }
            ActionChip(
                icon = Icons.Default.Computer,
                label = "Desktop",
                active = settings.desktopMode,
                modifier = Modifier.weight(1f)
            ) { viewModel.setSiteSettings { it.copy(desktopMode = !it.desktopMode) } }
            ActionChip(
                icon = Icons.Default.Share,
                label = "Share",
                active = false,
                modifier = Modifier.weight(1f)
            ) { onShareUrl() }
        }

        if (host.isNotBlank()) {
            GroupLabel("PRIVACY")
            GroupedContainer(colors) {
                ToggleRow(
                    title = "Shield",
                    subtitle = when {
                        !settings.shieldEnabled -> "Off for this site"
                        state.shieldBlockedCount == 1 -> "Blocked 1 tracker on this site"
                        else -> "Blocked ${state.shieldBlockedCount} trackers on this site"
                    },
                    checked = settings.shieldEnabled
                ) { viewModel.setSiteSettings { it.copy(shieldEnabled = !it.shieldEnabled) } }
                GroupDivider(colors)
                ToggleRow(
                    title = "JavaScript",
                    subtitle = if (settings.jsEnabled) "Allowed on this site" else "Blocked · reload to apply",
                    checked = settings.jsEnabled
                ) { viewModel.setSiteSettings { it.copy(jsEnabled = !it.jsEnabled) } }
                GroupDivider(colors)
                val cookieLabel = when {
                    isPrivate -> "Not stored in Private"
                    state.siteCookies.isEmpty() -> "No cookies for this site"
                    state.siteCookies.size == 1 -> "1 cookie"
                    else -> "${state.siteCookies.size} cookies"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Cookies & Storage", style = CobwebText.rowTitle, color = colors.textPrimary)
                        Text(cookieLabel, style = CobwebText.rowSubtitle, color = colors.textSecondary)
                        if (!isPrivate && state.siteCookies.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                state.siteCookies.joinToString(", "),
                                style = CobwebText.rowSubtitle,
                                color = colors.textMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!isPrivate) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(ChipShape)
                                .background(colors.surfaceElevated)
                                .combinedClickable(
                                    onClick = { viewModel.refreshSiteCookies() },
                                    onLongClick = { viewModel.clearSiteData() }
                                )
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Clear site", style = CobwebText.rowSubtitle, color = colors.danger, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                GroupDivider(colors)
                ToggleRow(
                    title = "Block third-party cookies",
                    subtitle = "Applies to all normal tabs",
                    checked = state.prefs.blockThirdPartyCookies
                ) { viewModel.updatePrefs { it.copy(blockThirdPartyCookies = !it.blockThirdPartyCookies) } }
            }

            GroupLabel("APPEARANCE & TOOLS")
            GroupedContainer(colors) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Zoom", style = CobwebText.rowTitle, color = colors.textPrimary, modifier = Modifier.weight(1f))
                    ZoomButton(Icons.Default.Remove, "Zoom out") {
                        viewModel.setSiteSettings { it.copy(zoomPercent = (it.zoomPercent - 10).coerceIn(50, 200)) }
                    }
                    Text(
                        "${settings.zoomPercent}%",
                        style = CobwebText.rowSubtitle,
                        color = colors.textPrimary,
                        modifier = Modifier.width(48.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    ZoomButton(Icons.Default.Add, "Zoom in") {
                        viewModel.setSiteSettings { it.copy(zoomPercent = (it.zoomPercent + 10).coerceIn(50, 200)) }
                    }
                }
                GroupDivider(colors)
                ActionRow(Icons.Default.MenuBook, "Reader Mode", "Clean, quiet reading view") {
                    viewModel.setSheet(SheetState.None)
                    viewModel.enterReaderMode()
                }
                GroupDivider(colors)
                ActionRow(
                    icon = Icons.Default.VisibilityOff,
                    title = "Curtain (Hide Element)",
                    subtitle = when (state.hiddenElements.size) {
                        0 -> "Pick an element to hide"
                        1 -> "1 hidden element · pick or edit CSS"
                        else -> "${state.hiddenElements.size} hidden elements · pick or edit CSS"
                    }
                ) {
                    viewModel.setSheet(SheetState.CurtainRules)
                }
                GroupDivider(colors)
                ToggleRow(
                    title = "Keep Site Awake",
                    subtitle = "Prevent this tab from sleeping under timeout",
                    checked = tab?.keepAwake == true
                ) { viewModel.toggleKeepAwake() }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                tab?.url.orEmpty(),
                style = CobwebText.rowSubtitle,
                color = colors.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(18.dp))
        GroupLabel("APP PERMISSIONS · ALL SITES")
        Text(
            "Camera, microphone and location are requested only when a site asks. Access you allow applies to all sites on this device.",
            style = CobwebText.rowSubtitle,
            color = colors.textSecondary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        GroupedContainer(colors) {
            AppPermissionsList()
        }
    }
}

@Composable
fun CurtainRulesSheet(
    state: UiState,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val host = state.siteSettings.host
    var css by remember(state.siteSettings.host, state.siteSettings.customCss) {
        mutableStateOf(state.siteSettings.customCss.orEmpty())
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 680.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 20.dp)
    ) {
        Text("Curtain rules", style = CobwebText.displayTitle, color = colors.textPrimary)
        Text(
            host.ifBlank { "Current site" },
            style = CobwebText.rowSubtitle,
            color = colors.textSecondary,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(ChipShape)
                .background(colors.accent)
                .combinedClickable(onClick = { viewModel.startCurtainPicker() }),
            contentAlignment = Alignment.Center
        ) {
            Text("Pick element", style = CobwebText.rowTitle, color = colors.onAccent, fontWeight = FontWeight.Medium)
        }

        Spacer(Modifier.height(18.dp))
        GroupLabel("HIDDEN ON THIS SITE (${state.hiddenElements.size})")
        GroupedContainer(colors) {
            if (state.hiddenElements.isEmpty()) {
                Text(
                    "No hidden elements yet.",
                    style = CobwebText.rowSubtitle,
                    color = colors.textMuted,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                state.hiddenElements.forEachIndexed { index, element ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            element.cssSelector,
                            style = CobwebText.rowSubtitle,
                            color = if (element.enabled) colors.textPrimary else colors.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = element.enabled,
                            onCheckedChange = { viewModel.toggleHiddenElement(element, it) }
                        )
                        IconButton(onClick = { viewModel.removeHiddenElement(element) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete rule ${element.cssSelector}", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (index < state.hiddenElements.lastIndex) GroupDivider(colors)
                }
                GroupDivider(colors)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .combinedClickable(onClick = { viewModel.clearHiddenElements() })
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Restore all on this site", style = CobwebText.rowSubtitle, color = colors.danger)
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        GroupLabel("CUSTOM CSS")
        Text(
            "Restyle this site only. @import, url() and scripts are removed on save.",
            style = CobwebText.rowSubtitle,
            color = colors.textSecondary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
                .clip(ChipShape)
                .background(colors.surfaceElevated)
                .border(1.dp, colors.hairline, ChipShape)
                .padding(12.dp)
        ) {
            BasicTextField(
                value = css,
                onValueChange = { css = it.take(20_000) },
                textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary, lineHeight = 18.sp),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 108.dp),
                decorationBox = { inner ->
                    if (css.isEmpty()) {
                        Text("/* e.g. .newsletter-popup { display: none !important; } */", fontSize = 13.sp, color = colors.textMuted)
                    }
                    inner()
                }
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(ChipShape)
                    .background(colors.accent)
                    .combinedClickable(onClick = { viewModel.updateCustomCss(css) }),
                contentAlignment = Alignment.Center
            ) {
                Text("Save CSS", style = CobwebText.rowTitle, color = colors.onAccent, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .height(48.dp)
                    .clip(ChipShape)
                    .background(colors.surfaceElevated)
                    .combinedClickable(onClick = {
                        css = ""
                        viewModel.updateCustomCss("")
                    }),
                contentAlignment = Alignment.Center
            ) {
                Text("Clear", style = CobwebText.rowTitle, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun ConnectionPill(secure: Boolean, privateTab: Boolean) {
    val colors = cobwebPalette
    val text = when {
        secure && privateTab -> "Private · HTTPS"
        secure -> "Secure · HTTPS"
        else -> "Not private"
    }
    val tint = if (secure) colors.success else colors.danger
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(tint))
        Spacer(Modifier.width(6.dp))
        Text(text, style = CobwebText.badgeCount, color = if (secure) colors.textPrimary else colors.danger)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = cobwebPalette
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(ChipShape)
            .background(if (active) colors.surfaceElevated else colors.surface)
            .border(1.dp, if (active) colors.hairline else colors.hairline.copy(alpha = 0.6f), ChipShape)
            .combinedClickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = CobwebText.badgeCount, color = colors.textSecondary, maxLines = 1)
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        style = CobwebText.sectionLabel,
        color = cobwebPalette.textSecondary,
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun GroupedContainer(colors: CobwebColors, content: @Composable () -> Unit) {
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

@Composable
private fun GroupDivider(colors: CobwebColors) {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(colors.hairline))
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: () -> Unit) {
    val colors = cobwebPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .combinedClickable(onClick = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = CobwebText.rowTitle, color = colors.textPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = CobwebText.rowSubtitle, color = colors.textSecondary)
            }
        }
        Switch(checked = checked, onCheckedChange = { onChange() })
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = cobwebPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = CobwebText.rowTitle, color = colors.textPrimary)
            Text(subtitle, style = CobwebText.rowSubtitle, color = colors.textSecondary)
        }
        Text("›", fontSize = 20.sp, color = colors.textMuted)
    }
}

@Composable
private fun ZoomButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(ChipShape)
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = cobwebPalette.textPrimary, modifier = Modifier.size(18.dp))
    }
}
