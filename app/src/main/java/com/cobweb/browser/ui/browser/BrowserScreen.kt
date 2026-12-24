package com.cobweb.browser.ui.browser

import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.ui.library.BookmarksSheet
import com.cobweb.browser.ui.library.DownloadsSheet
import com.cobweb.browser.ui.library.HistorySheet
import com.cobweb.browser.ui.reader.ReaderOverlay
import com.cobweb.browser.ui.settings.SettingsScreen
import com.cobweb.browser.ui.site.SiteCardSheet
import com.cobweb.browser.ui.tabs.SpacesSheet
import com.cobweb.browser.ui.tabs.TabSwitcherSheet
import com.cobweb.browser.ui.theme.SpaceAccents

@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    state: UiState,
    viewModel: BrowserViewModel,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenDownload: (String) -> Unit,
    onEnterPip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    var menuOpen by remember { mutableStateOf(false) }
    val activeTab = state.activeTab()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = modifier.fillMaxSize().background(colors.canvas)) {
        if (state.readerArticle != null) {
            ReaderOverlay(state, viewModel, Modifier.fillMaxSize())
        } else {
            Column(Modifier.fillMaxSize()) {
                if (state.isLoadingPage) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(colors.surfaceElevated)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(state.progress.coerceIn(2, 100) / 100f)
                                .height(2.dp)
                                .background(if (activeTab?.isPrivate == true) colors.privateAccent else SpaceAccents.color(
                                    state.spaces.firstOrNull { it.id == state.activeSpaceId }?.colorHex ?: SpaceAccents.SLATE
                                ))
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    if (activeTab != null && activeTab.url != BrowserViewModel.NEW_TAB_URL) {
                        WebViewHost(activeTab, viewModel)
                    } else {
                        NewTabScreen(state, viewModel)
                    }
                    FindOnPageBar(state, viewModel, Modifier.align(Alignment.TopCenter))
                }
                BottomOmniboxPill(
                    state = state,
                    viewModel = viewModel,
                    onMore = { menuOpen = true },
                    modifier = Modifier.then(if (state.isLoadingPage) Modifier.padding(top = 2.dp) else Modifier)
                )
            }
        }

        // Overflow menu anchored above the bottom pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 64.dp + navInset, end = 12.dp)
        ) {
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                @Composable
                fun Item(text: String, onClick: () -> Unit) {
                    DropdownMenuItem(text = { Text(text, fontSize = 14.sp) }, onClick = { menuOpen = false; onClick() })
                }
                Item("New Tab") { viewModel.newTab() }
                Item("New Private Tab") { viewModel.newTab(private = true) }
                Item(if (state.isLoadingPage) "Stop Loading" else "Reload") {
                    if (state.isLoadingPage) viewModel.stopLoading() else viewModel.reload()
                }
                Item("Add Bookmark") { viewModel.addBookmark() }
                Item("Find on Page") { viewModel.setFindOpen(true) }
                Item("Reading Mode") { viewModel.enterReaderMode() }
                Item("Hide Element") { viewModel.startCurtainPicker() }
                Item("Share") { onShareUrl() }
                Item("Copy URL") { onCopyUrl() }
                HorizontalDivider(color = colors.hairline)
                Item("Bookmarks") { viewModel.setSheet(SheetState.Bookmarks) }
                Item("History") { viewModel.setSheet(SheetState.History) }
                Item("Downloads") { viewModel.refreshDownloads(); viewModel.setSheet(SheetState.Downloads) }
                Item("Settings") { viewModel.setSheet(SheetState.Settings) }
            }
        }

        // Curtain element picker bar
        if (state.curtainActive) {
            CurtainBar(state, viewModel, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp + navInset))
        }

        // SSL blocking interstitial — never auto-proceeds
        state.sslErrorHost?.let { host ->
            BlockingInterstitial(
                title = "Connection is not private",
                message = "Cobweb could not verify the certificate for $host. Your data was not sent.",
                confirmLabel = "Go Back",
                onConfirm = { viewModel.onSslErrorDismiss() },
                modifier = Modifier.fillMaxSize()
            )
        }

        // HTTPS-first fallback warning
        state.httpFallbackPromptHost?.let { host ->
            BlockingInterstitial(
                title = "Not secure connection",
                message = "$host does not support HTTPS. Continue over HTTP anyway?",
                confirmLabel = "Continue over HTTP",
                onConfirm = { viewModel.allowHttpForHost(host) },
                onCancel = { viewModel.dismissHttpFallback() },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Fullscreen video / PiP
        if (state.fullscreenVideo) {
            FullscreenVideoOverlay(viewModel.fullscreenView, onPictureInPicture = onEnterPip, modifier = Modifier.fillMaxSize())
        }

        // Undo close tab snackbar
        state.undoCloseTab?.let { _ ->
            Snackbar(
                action = { TextButton(onClick = { viewModel.undoCloseTab() }) { Text("Undo") } },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 76.dp + navInset)
            ) {
                Text("Tab closed", fontSize = 14.sp)
            }
        }

        state.toast?.let { message ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 80.dp + navInset)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.textPrimary)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(message, color = colors.surface, fontSize = 13.sp)
            }
        }

        // Modal sheets
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        if (state.sheet != SheetState.None) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.setSheet(SheetState.None) },
                sheetState = sheetState,
                containerColor = colors.surface
            ) {
                when (state.sheet) {
                    SheetState.TabSwitcher -> TabSwitcherSheet(state, viewModel)
                    SheetState.SiteCard -> SiteCardSheet(state, viewModel, onCopyUrl, onShareUrl)
                    SheetState.Bookmarks -> BookmarksSheet(state, viewModel)
                    SheetState.History -> HistorySheet(state, viewModel)
                    SheetState.Downloads -> DownloadsSheet(state, viewModel, onOpenDownload)
                    SheetState.Settings -> SettingsScreen(state, viewModel, onExportBackup, onImportBackup)
                    SheetState.Spaces -> SpacesSheet(state, viewModel)
                    SheetState.None -> Unit
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CurtainBar(state: UiState, viewModel: BrowserViewModel, modifier: Modifier = Modifier) {
    val colors = cobwebPalette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            state.curtainCandidate?.label ?: "Tap an element to hide…",
            fontSize = 13.sp, color = colors.textPrimary,
            maxLines = 1, modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        TextButton(onClick = { viewModel.cancelCurtainPicker() }) { Text("Cancel") }
        TextButton(
            enabled = state.curtainCandidate != null,
            onClick = { viewModel.confirmCurtainHide() }
        ) { Text("Hide", fontWeight = FontWeight.SemiBold) }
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
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.danger)
        Spacer(Modifier.height(12.dp))
        Text(message, fontSize = 15.sp, color = colors.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Row {
            if (onCancel != null) {
                TextButton(onClick = onCancel) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
            }
            TextButton(onClick = onConfirm) { Text(confirmLabel, fontWeight = FontWeight.SemiBold) }
        }
    }
}
