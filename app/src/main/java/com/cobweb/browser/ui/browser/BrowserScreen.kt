@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobweb.browser.ui.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.PeekLink
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.library.LibraryContainer
import com.cobweb.browser.ui.reader.ReaderOverlay
import com.cobweb.browser.ui.settings.SettingsScreen
import com.cobweb.browser.ui.site.CurtainRulesSheet
import com.cobweb.browser.ui.site.SiteCardSheet
import com.cobweb.browser.ui.tabs.SpacesSheet
import com.cobweb.browser.ui.tabs.TabSwitcherSheet
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.SheetTopShape
import com.cobweb.browser.ui.theme.cobwebPalette
import com.cobweb.browser.ui.theme.cobwebReducedMotion
import com.cobweb.browser.ui.theme.frosted
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    state: UiState,
    viewModel: BrowserViewModel,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onPickSyncFolder: () -> Unit,
    onOpenDownload: (String) -> Unit,
    onEnterPip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    var menuOpen by remember { mutableStateOf(false) }
    val activeTab = state.activeTab()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Split View is available from compact-large widths (~600dp) and up.
    val expandedWidth = LocalConfiguration.current.screenWidthDp >= 600
    val secondary = state.secondaryTabId?.let { id -> state.tabs.firstOrNull { it.id == id } }
    val splitActive = state.splitView && expandedWidth && secondary != null && secondary.id != activeTab?.id
    val haptic = LocalHapticFeedback.current

    Box(modifier = modifier.fillMaxSize().background(colors.canvas)) {
        if (state.readerArticle != null) {
            ReaderOverlay(state, viewModel, Modifier.fillMaxSize())
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (splitActive && activeTab != null && secondary != null) {
                        Row(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                if (activeTab.url == BrowserViewModel.NEW_TAB_URL) NewTabScreen(state, viewModel)
                                else WebViewHost(activeTab, viewModel, rendererEpoch = state.rendererEpoch)
                            }
                            VerticalDivider(color = colors.hairline, thickness = 1.dp)
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                if (secondary.url == BrowserViewModel.NEW_TAB_URL) NewTabScreen(state, viewModel)
                                else WebViewHost(secondary, viewModel, rendererEpoch = state.rendererEpoch)
                            }
                        }
                    } else if (activeTab != null && activeTab.url != BrowserViewModel.NEW_TAB_URL) {
                        WebViewHost(activeTab, viewModel, rendererEpoch = state.rendererEpoch)
                    } else {
                        NewTabScreen(state, viewModel)
                    }
                    FindOnPageBar(state, viewModel, Modifier.align(Alignment.TopCenter))
                }
                BottomOmniboxPill(
                    state = state,
                    viewModel = viewModel,
                    onMore = { menuOpen = true }
                )
            }
        }

        // Overflow menu anchored above the bottom pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 68.dp + navInset, end = 12.dp)
        ) {
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = colors.surface
            ) {
                @Composable
                fun Item(text: String, enabled: Boolean = true, onClick: () -> Unit) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text,
                                style = CobwebText.rowTitle,
                                color = if (enabled) colors.textPrimary else colors.textMuted
                            )
                        },
                        onClick = { menuOpen = false; onClick() },
                        enabled = enabled,
                        modifier = Modifier.height(48.dp)
                    )
                }
                Item("New tab") { viewModel.newTab() }
                Item("New private tab") { viewModel.newTab(private = true) }
                Item(if (state.isLoadingPage) "Stop loading" else "Reload") {
                    if (state.isLoadingPage) viewModel.stopLoading() else viewModel.reload()
                }
                Item("Back") { viewModel.goBack() }
                Item("Forward", enabled = state.canGoForward) { viewModel.goForward() }
                Item("Bookmark") { viewModel.addBookmark() }
                Item("Reading mode") { viewModel.enterReaderMode() }
                Item("Hide element") { viewModel.startCurtainPicker() }
                Item("Find on page") { viewModel.setFindOpen(true) }
                Item("Save page offline") { viewModel.savePageOffline() }
                Item("Share") { onShareUrl() }
                Item("Copy URL") { onCopyUrl() }
                if (expandedWidth) {
                    Item(if (state.splitView) "Close Split View" else "Split View") {
                        viewModel.setSplitView(!state.splitView)
                    }
                }
                HorizontalDivider(color = colors.hairline)
                Item("Downloads") { viewModel.refreshDownloads(); viewModel.setSheet(SheetState.Downloads) }
                Item("Settings") { viewModel.setSheet(SheetState.Settings) }
            }
        }

        // Curtain element picker bar
        if (state.curtainActive) {
            CurtainBar(state, viewModel, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp + navInset))
        }

        // Curtain undo snackbar
        state.curtainUndo?.let { entity ->
            Snackbar(
                action = {
                    TextButton(onClick = { viewModel.undoCurtainHide() }) {
                        Text("Undo", color = colors.accent, fontWeight = FontWeight.SemiBold)
                    }
                },
                containerColor = colors.textPrimary,
                contentColor = colors.surface,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 72.dp + navInset)
            ) {
                Text("Hidden on this site · ${entity.cssSelector}", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Undo close tab snackbar (backed by a multi-step stack)
        if (state.curtainUndo == null && state.undoCloseTab != null) {
            Snackbar(
                action = {
                    TextButton(onClick = { viewModel.undoCloseTab() }) {
                        Text("Undo", color = colors.accent, fontWeight = FontWeight.SemiBold)
                    }
                },
                containerColor = colors.textPrimary,
                contentColor = colors.surface,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 72.dp + navInset)
            ) {
                Text("Tab closed", fontSize = 14.sp)
            }
        }

        state.toast?.let { message ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 120.dp + navInset)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.textPrimary)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(message, color = colors.surface, style = CobwebText.rowSubtitle)
            }
        }

        // SSL blocking interstitial — never auto-proceeds
        state.sslErrorHost?.let { host ->
            BlockingInterstitial(
                title = "Connection is not private",
                message = "Cobweb could not verify the certificate for $host. Your data was not sent.",
                confirmLabel = "Go back",
                onConfirm = { viewModel.onSslErrorDismiss() },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Cleartext fallback warning — never silently downgrades
        state.httpFallbackPromptHost?.let { host ->
            BlockingInterstitial(
                title = "HTTPS is unavailable",
                message = "$host does not support HTTPS. Cobweb blocks plain HTTP by default. Open it over HTTP in your browser instead?",
                confirmLabel = "Open over HTTP",
                onConfirm = { viewModel.allowHttpForHost(host) },
                onCancel = { viewModel.dismissHttpFallback() },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Fullscreen video with UI-spoofing warning pill and swipe-down exit
        if (state.fullscreenVideo) {
            FullscreenVideoOverlay(
                view = viewModel.fullscreenView,
                hint = state.fullscreenHint,
                onPictureInPicture = onEnterPip,
                onExit = { viewModel.exitFullscreen() },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Link Peek sheet
        state.peekLink?.let { link ->
            val peekState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.dismissPeek() },
                sheetState = peekState,
                containerColor = colors.surface,
                shape = SheetTopShape
            ) {
                PeekSheet(link, viewModel)
            }
        }

        // Modal sheets
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        if (state.sheet != SheetState.None) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.setSheet(SheetState.None) },
                sheetState = sheetState,
                containerColor = colors.surface,
                shape = SheetTopShape
            ) {
                when (state.sheet) {
                    SheetState.TabSwitcher -> TabSwitcherSheet(state, viewModel)
                    SheetState.SiteCard -> SiteCardSheet(state, viewModel, onCopyUrl, onShareUrl)
                    SheetState.CurtainRules -> CurtainRulesSheet(state, viewModel)
                    SheetState.Bookmarks -> LibraryContainer(state, viewModel, "bookmarks", onOpenDownload)
                    SheetState.History -> LibraryContainer(state, viewModel, "history", onOpenDownload)
                    SheetState.Downloads -> LibraryContainer(state, viewModel, "downloads", onOpenDownload)
                    SheetState.Settings -> SettingsScreen(state, viewModel, onExportBackup, onImportBackup, onPickSyncFolder)
                    SheetState.Spaces -> SpacesSheet(state, viewModel)
                    SheetState.None -> Unit
                }
            }
        }
    }
}

@Composable
private fun PeekSheet(link: PeekLink, viewModel: BrowserViewModel) {
    val colors = cobwebPalette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Text("Link preview", style = CobwebText.sectionLabel, color = colors.textSecondary)
        Spacer(Modifier.height(8.dp))
        Text(
            text = link.label.ifBlank { UrlClassifier.displayDomain(link.url).ifBlank { link.url } },
            style = CobwebText.pageTitle,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(link.url, style = CobwebText.rowSubtitle, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accent)
                    .combinedClickable(onClick = { viewModel.openPeekInTab() }),
                contentAlignment = Alignment.Center
            ) {
                Text("Open in Tab", color = colors.onAccent, style = CobwebText.rowTitle, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceElevated)
                    .combinedClickable(onClick = { viewModel.dismissPeek() }),
                contentAlignment = Alignment.Center
            ) {
                Text("Close", color = colors.textPrimary, style = CobwebText.rowTitle)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CurtainBar(state: UiState, viewModel: BrowserViewModel, modifier: Modifier = Modifier) {
    val colors = cobwebPalette
    val candidate = state.curtainCandidate
    val reducedMotion = cobwebReducedMotion
    // After a tap, preview the selector briefly, then hide it and offer Undo.
    LaunchedEffect(candidate?.selector, reducedMotion) {
        if (candidate != null) {
            if (!reducedMotion) delay(550)
            viewModel.confirmCurtainHide()
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceElevated)
            .drawBehind {
                drawRoundRect(
                    color = Color(0xFF6366F1),
                    topLeft = Offset(0.75.dp.toPx(), 0.75.dp.toPx()),
                    size = Size(size.width - 1.5.dp.toPx(), size.height - 1.5.dp.toPx()),
                    cornerRadius = CornerRadius(size.height / 2f),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))
                    )
                )
            }
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = candidate?.selector ?: "Tap an element to hide",
            style = CobwebText.rowSubtitle,
            color = if (candidate != null) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = { viewModel.cancelCurtainPicker() }) {
            Text("Cancel", color = colors.textSecondary, fontSize = 14.sp)
        }
    }
}

@Composable
private fun BlockingInterstitial(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    Column(
        modifier = modifier
            .background(colors.canvas)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = CobwebText.displayTitle, color = colors.danger, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(message, style = CobwebText.rowTitle, color = colors.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onCancel != null) {
                TextButton(onClick = onCancel, modifier = Modifier.height(48.dp)) {
                    Text("Stay secure", color = colors.textSecondary)
                }
                Spacer(Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accent)
                    .combinedClickable(onClick = onConfirm)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(confirmLabel, color = colors.onAccent, style = CobwebText.rowTitle, fontWeight = FontWeight.Medium)
            }
        }
    }
}
