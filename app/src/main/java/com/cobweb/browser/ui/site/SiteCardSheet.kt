package com.cobweb.browser.ui.site

import androidx.compose.material3.IconButton
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.components.LetterBadge
import com.cobweb.browser.ui.theme.SheetTopShape
import com.cobweb.browser.ui.theme.SpaceAccents

@OptIn(ExperimentalFoundationApi::class)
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
    val accent = state.spaces.firstOrNull { it.id == state.activeSpaceId }?.colorHex ?: SpaceAccents.SLATE
    val settings = state.siteSettings

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SheetTopShape)
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LetterBadge(host, accent, colors.surface, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(host.ifBlank { "This page" }, fontSize = 20.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (state.secure) "Connection is secure" else "Not secure",
                    fontSize = 12.sp,
                    color = if (state.secure) colors.textSecondary else colors.danger
                )
            }
            Icon(
                Icons.Default.Shield,
                contentDescription = if (settings.shieldEnabled) "Shield active" else "Shield off",
                tint = if (settings.shieldEnabled) SpaceAccents.color(SpaceAccents.SAGE) else colors.textDisabled
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            tab?.url.orEmpty(),
            fontSize = 12.sp,
            color = colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = colors.hairline)

        if (host.isNotBlank()) {
            ToggleRow("Shield (Ads & Trackers)", if (settings.shieldEnabled) "${state.shieldBlockedCount} blocked" else "Off", settings.shieldEnabled) {
                viewModel.setSiteSettings { it.copy(shieldEnabled = !it.shieldEnabled) }
            }
            ToggleRow("Desktop Site", null, settings.desktopMode) {
                viewModel.setSiteSettings { it.copy(desktopMode = !it.desktopMode) }
            }
            ToggleRow("JavaScript", null, settings.jsEnabled) {
                viewModel.setSiteSettings { it.copy(jsEnabled = !it.jsEnabled) }
            }
            ToggleRow("Keep Awake", "Prevent tab sleeping", tab?.keepAwake ?: false) {
                viewModel.toggleKeepAwake()
            }
        }

        HorizontalDivider(color = colors.hairline)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Page Zoom", fontSize = 15.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
            ActionChip("-") { viewModel.setSiteSettings { it.copy(zoomPercent = (it.zoomPercent - 10).coerceIn(50, 200)) } }
            Spacer(Modifier.width(8.dp))
            Text("${settings.zoomPercent}%", fontSize = 13.sp, color = colors.textPrimary)
            Spacer(Modifier.width(8.dp))
            ActionChip("+") { viewModel.setSiteSettings { it.copy(zoomPercent = (it.zoomPercent + 10).coerceIn(50, 200)) } }
        }
        HorizontalDivider(color = colors.hairline)

        ActionRow(Icons.Default.MenuBook, "Reading Mode") { viewModel.enterReaderMode(); viewModel.setSheet(com.cobweb.browser.data.model.SheetState.None) }
        ActionRow(Icons.Default.VisibilityOff, "Hide Element (Curtain)") { viewModel.startCurtainPicker() }
        ActionRow(Icons.Default.Search, "Find on Page") { viewModel.setSheet(com.cobweb.browser.data.model.SheetState.None); viewModel.setFindOpen(true) }
        ActionRow(Icons.Default.ContentCopy, "Copy URL", onCopyUrl)
        ActionRow(Icons.Default.Share, "Share", onShareUrl)

        if (state.hiddenElements.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Hidden elements (${state.hiddenElements.size})",
                fontSize = 12.sp,
                color = colors.textSecondary
            )
            LazyColumn(modifier = Modifier.height(104.dp)) {
                items(state.hiddenElements) { el ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(el.cssSelector, fontSize = 12.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.removeHiddenElement(el) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Restore element")
                        }
                    }
                }
            }
            Text(
                "Clear all hidden elements on $host",
                fontSize = 12.sp,
                color = colors.danger,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(onClick = { viewModel.clearHiddenElements() })
                    .padding(vertical = 8.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: () -> Unit) {
    val colors = cobwebPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .combinedClickable(onClick = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = colors.textPrimary)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = { onChange() })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionChip(label: String, onClick: () -> Unit) {
    val colors = cobwebPalette
    Text(
        label,
        fontSize = 15.sp,
        color = colors.textPrimary,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceElevated)
            .combinedClickable(onClick = onClick)
            .padding(top = 14.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = cobwebPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .combinedClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        Text(label, fontSize = 15.sp, color = colors.textPrimary)
    }
}
