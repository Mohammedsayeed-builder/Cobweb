@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobweb.browser.ui.browser

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.OmniboxSuggestion
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.components.EngineBadge
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.PillShape
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.cobwebPalette
import com.cobweb.browser.ui.theme.cobwebReducedMotion
import com.cobweb.browser.ui.theme.frosted
import kotlin.math.abs

@Composable
fun BottomOmniboxPill(
    state: UiState,
    viewModel: BrowserViewModel,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val activeTab = state.activeTab()
    val isPrivate = activeTab?.isPrivate == true
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    if (state.omniboxExpanded) {
        OmniboxEditing(
            state = state,
            viewModel = viewModel,
            isPrivate = isPrivate,
            modifier = modifier
                .fillMaxWidth()
                .imePadding()
        )
        return
    }

    val haptic = LocalHapticFeedback.current
    val space = state.spaces.firstOrNull { it.id == state.activeSpaceId }
    val accentHex = if (isPrivate) null else space?.colorHex ?: SpaceAccents.GRAPHITE
    val statusAccent = if (isPrivate) colors.privateAccent else SpaceAccents.color(accentHex ?: SpaceAccents.GRAPHITE)
    val tabCount = state.tabs.count { tab ->
        if (isPrivate) tab.isPrivate else !tab.isPrivate && tab.spaceId == state.activeSpaceId
    }
    val hasSiteActivity = state.shieldBlockedCount > 0 || state.hiddenElements.isNotEmpty()
    val collapsed = state.pillCollapsed
    val reducedMotion = cobwebReducedMotion
    val pillHeight by animateDpAsState(
        targetValue = if (collapsed) 42.dp else 52.dp,
        animationSpec = if (reducedMotion) snap() else tween(150),
        label = "pillHeight"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 8.dp + navInset)
    ) {
        var dragX by remember { mutableFloatStateOf(0f) }
        var dragY by remember { mutableFloatStateOf(0f) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pillHeight)
                .clip(PillShape)
                .background(frosted(if (isPrivate) colors.privateBg else colors.surface))
                .border(
                    width = if (isPrivate) 1.5.dp else 1.dp,
                    color = if (isPrivate) colors.privateAccent.copy(alpha = 0.7f) else colors.hairline,
                    shape = PillShape
                )
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragX = 0f; dragY = 0f },
                        onDrag = { change, amount ->
                            change.consume()
                            dragX += amount.x
                            dragY += amount.y
                        },
                        onDragEnd = {
                            when {
                                dragY < -56f && abs(dragY) > abs(dragX) -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setSheet(SheetState.TabSwitcher)
                                }
                                dragX > 60f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.onPillSwipe(-1)
                                }
                                dragX < -60f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.onPillSwipe(1)
                                }
                            }
                            dragX = 0f
                            dragY = 0f
                        }
                    )
                }
        ) {
            // Progress hairline tucked along the top inner edge of the pill.
            if (state.isLoadingPage) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(colors.hairline.copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((state.progress.coerceIn(4, 100) / 100f))
                            .height(2.dp)
                            .background(statusAccent)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().height(pillHeight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Site status / Shield button
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .combinedClickable(onClick = { viewModel.setSheet(SheetState.SiteCard) }),
                    contentAlignment = Alignment.Center
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Icon(
                            imageVector = if (state.secure) Icons.Default.Shield else Icons.Default.Public,
                            contentDescription = when {
                                !state.secure -> "Not secure · site controls"
                                hasSiteActivity -> "Site controls · ${state.shieldBlockedCount} blocked"
                                else -> "Site controls"
                            },
                            tint = if (!state.secure) colors.danger else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        if (hasSiteActivity) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (isPrivate) colors.privateAccent else colors.success)
                            )
                        }
                    }
                }

                // Centered domain-only label
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(pillHeight)
                        .combinedClickable(
                            onClick = { viewModel.setOmniboxExpanded(true) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.addBookmark()
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isPrivate) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = "Private tab",
                            tint = colors.privateAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    val domain = UrlClassifier.displayDomain(activeTab?.url.orEmpty()).ifBlank { state.addressText }
                    val idleLabel = when {
                        activeTab == null || activeTab.url == BrowserViewModel.NEW_TAB_URL ->
                            space?.name?.let { "$it · Search or enter address" } ?: "Search or enter address"
                        else -> domain
                    }
                    Text(
                        text = idleLabel,
                        style = CobwebText.omniboxDomain,
                        color = if (activeTab == null || activeTab.url == BrowserViewModel.NEW_TAB_URL) colors.textMuted else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                // Tab switcher rounded-square count badge
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .combinedClickable(onClick = { viewModel.setSheet(SheetState.TabSwitcher) }),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .border(1.5.dp, if (isPrivate) colors.privateAccent else colors.textPrimary, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (tabCount > 99) "∞" else tabCount.coerceAtLeast(1).toString(),
                            style = CobwebText.badgeCount,
                            color = if (isPrivate) colors.privateAccent else colors.textPrimary
                        )
                    }
                }

                // Overflow menu
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .combinedClickable(onClick = onMore),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Menu",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OmniboxEditing(
    state: UiState,
    viewModel: BrowserViewModel,
    isPrivate: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val focusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var showAllCommands by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    val local = state.localSuggestions
    val remote = state.suggestions.filter { candidate -> local.none { it.value == candidate } }

    Column(
        modifier = modifier
            .background(colors.canvas.copy(alpha = 0.96f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (local.isNotEmpty() || remote.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
            ) {
                LazyColumn {
                    itemsIndexed(local, key = { _, item -> "local-${item.kind}-${item.value}" }) { index, item ->
                        SuggestionRow(item, isPrivate, colors, onClick = {
                            viewModel.onAddressChanged(item.value)
                            viewModel.submitInput(item.value, private = isPrivate)
                            keyboard?.hide()
                        })
                        if (index < local.lastIndex || remote.isNotEmpty()) {
                            HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
                        }
                    }
                    itemsIndexed(remote, key = { _, value -> "remote-$value" }) { index, value ->
                        val item = OmniboxSuggestion(value = value, label = "Search suggestion", kind = "remote")
                        SuggestionRow(item, isPrivate, colors, onClick = {
                            viewModel.onAddressChanged(value)
                            viewModel.submitInput(value, private = isPrivate)
                            keyboard?.hide()
                        })
                        if (index < remote.lastIndex) HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(PillShape)
                .background(if (isPrivate) colors.privateBg else colors.surface)
                .border(1.dp, if (isPrivate) colors.privateAccent.copy(alpha = 0.7f) else colors.hairline, PillShape)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.setOmniboxExpanded(false); keyboard?.hide() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close address bar", tint = colors.textSecondary)
            }
            EngineBadge(
                engineKey = state.prefs.searchEngine,
                privateMode = isPrivate,
                size = 24.dp
            )
            Spacer(Modifier.width(6.dp))
            BasicTextField(
                value = state.addressText,
                onValueChange = viewModel::onAddressChanged,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .padding(horizontal = 4.dp),
                singleLine = true,
                cursorBrush = SolidColor(if (isPrivate) colors.privateAccent else colors.accent),
                textStyle = TextStyle(fontSize = 15.sp, color = colors.textPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                keyboardActions = KeyboardActions(onGo = {
                    viewModel.submitInput(state.addressText, private = isPrivate)
                    keyboard?.hide()
                }),
                decorationBox = { inner ->
                    if (state.addressText.isEmpty()) {
                        Text(
                            if (isPrivate) "Search privately or enter address" else "Search or enter address",
                            style = CobwebText.omniboxDomain,
                            color = colors.textMuted
                        )
                    }
                    inner()
                }
            )
            if (state.addressText.isEmpty()) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .combinedClickable(onClick = {
                            clipboard.getText()?.let { viewModel.onAddressChanged(it.text) }
                        }),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Paste", fontSize = 13.sp, color = if (isPrivate) colors.privateAccent else colors.accent)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .combinedClickable(onClick = { viewModel.onAddressChanged("") }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Clear address", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                }
            }
            val canSubmit = state.addressText.isNotBlank()
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(PillShape)
                    .background(
                        if (canSubmit) (if (isPrivate) colors.privateAccent else colors.accent)
                        else colors.surfaceElevated
                    )
                    .combinedClickable(onClick = {
                        if (canSubmit) {
                            viewModel.submitInput(state.addressText, private = isPrivate)
                            keyboard?.hide()
                        }
                    })
                    .semantics { contentDescription = "Go" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = if (canSubmit) (if (isPrivate) Color(0xFF141219) else colors.onAccent) else colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (local.any { it.kind == "command" } || showAllCommands) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "/ commands · ${com.cobweb.browser.search.OmniboxCommands.shortcutHint()} searches",
                style = CobwebText.rowSubtitle,
                color = colors.textMuted,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuggestionRow(
    item: OmniboxSuggestion,
    isPrivate: Boolean,
    colors: com.cobweb.browser.ui.theme.CobwebColors,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = when (item.kind) {
            "bookmark" -> Icons.Default.BookmarkBorder
            "history" -> Icons.Default.History
            "command" -> Icons.Default.Search
            "tab" -> Icons.Default.Public
            else -> Icons.Default.Search
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (item.kind == "command") (if (isPrivate) colors.privateAccent else colors.accent) else colors.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (item.kind == "command") item.value else item.label.ifBlank { item.value },
                style = CobwebText.rowTitle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.kind != "command") {
                Text(
                    text = when (item.kind) {
                        "tab" -> "Open tab · ${item.value}"
                        "bookmark" -> "Bookmark · ${item.value}"
                        "history" -> "History · ${item.value}"
                        else -> item.value
                    },
                    style = CobwebText.rowSubtitle,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(item.label, style = CobwebText.rowSubtitle, color = colors.textSecondary, maxLines = 1)
            }
        }
    }
}
