package com.cobweb.browser.ui.browser

import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.ui.theme.PillShape
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.tintAccent

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BottomOmniboxPill(
    state: UiState,
    viewModel: BrowserViewModel,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val haptic = LocalHapticFeedback.current
    val activeSpace = state.spaces.firstOrNull { it.id == state.activeSpaceId }
    val accent = activeSpace?.colorHex ?: SpaceAccents.SLATE
    val isPrivate = state.activeTab()?.isPrivate == true
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val tabCount = state.tabs.count { !it.isPrivate || isPrivate }

    if (state.omniboxExpanded) {
        OmniboxEditing(
            state = state,
            viewModel = viewModel,
            accent = accent,
            isPrivate = isPrivate,
            modifier = modifier
                .fillMaxWidth()
                .imePadding()
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 10.dp + navInset)
    ) {
        AnimatedVisibility(visible = state.isLoadingPage) {
            LinearProgressHairline(state.progress, if (isPrivate) colors.privateAccent else SpaceAccents.color(accent))
        }
        var dragX by remember { mutableFloatStateOf(0f) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (state.pillCollapsed) 40.dp else 56.dp)
                .clip(PillShape)
                .background(if (isPrivate) colors.privateBg else colors.surface)
                .border(
                    width = if (isPrivate) 1.5.dp else 1.dp,
                    color = if (isPrivate) colors.privateAccent else colors.hairline,
                    shape = PillShape
                )
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragX = 0f },
                        onHorizontalDrag = { _, delta -> dragX += delta },
                        onDragEnd = {
                            if (kotlin.math.abs(dragX) > 60f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.onPillSwipe(if (dragX > 0) -1 else 1)
                            }
                            dragX = 0f
                        }
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.width(6.dp))
            // Shield / secure lock opens Site Card.
            IconButton(
                onClick = { viewModel.setSheet(com.cobweb.browser.data.model.SheetState.SiteCard) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (state.siteSettings.shieldEnabled) Icons.Default.Shield else Icons.Default.Public,
                    contentDescription = if (state.secure) "Secure connection and site controls" else "Not secure connection",
                    tint = if (state.secure) colors.textPrimary else colors.danger
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .combinedClickable(
                        onClick = { viewModel.setOmniboxExpanded(true) },
                        onLongClick = { viewModel.addBookmark() }
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isPrivate) colors.privateAccent else SpaceAccents.color(accent))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isPrivate) "Private · ${state.addressText}" else state.addressText.ifBlank { activeSpace?.name ?: "Search or enter address" },
                    style = TextStyle(fontSize = 15.sp, color = if (state.addressText.isBlank()) colors.textSecondary else colors.textPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!state.secure && state.addressText.isNotBlank()) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Lock, contentDescription = "Not secure", tint = colors.danger, modifier = Modifier.size(14.dp))
                }
            }

            // Tab count badge -> Tab Switcher.
            IconButton(
                onClick = { viewModel.setSheet(com.cobweb.browser.data.model.SheetState.TabSwitcher) },
                modifier = Modifier.size(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp, 26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isPrivate) colors.privateBg else colors.surfaceElevated)
                        .border(1.dp, colors.hairline, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tabCount.toString(), fontSize = 13.sp, color = colors.textPrimary)
                }
            }
            IconButton(onClick = onMore, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = colors.textPrimary)
            }
            Spacer(Modifier.width(2.dp))
        }
    }
}

@Composable
private fun LinearProgressHairline(progress: Int, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .height(2.dp)
            .background(cobwebPalette.surfaceElevated)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = (progress.coerceIn(0, 100) / 100f).coerceAtLeast(0.04f))
                .height(2.dp)
                .background(color)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OmniboxEditing(
    state: UiState,
    viewModel: BrowserViewModel,
    accent: String,
    isPrivate: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val focusRequester = remember { FocusRequester() }
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    androidx.compose.runtime.LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val suggestions = (state.historyMatches.map { it.url to it.title } +
        state.suggestions.map { it to "Search suggestion" })
        .distinctBy { it.first }.take(8)

    Column(
        modifier = modifier
            .background(if (isPrivate) colors.privateBg else colors.canvas)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (suggestions.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(colors.surface)
            ) {
                suggestions.reversed().forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 16.dp)
                            .combinedClickable(onClick = {
                                viewModel.onAddressChanged(value)
                                viewModel.submitInput(value, private = isPrivate)
                                keyboard?.hide()
                            }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (value.contains(" ") || value.startsWith("?")) Icons.Default.Search else Icons.Default.Public,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.textPrimary, fontSize = 15.sp)
                            if (label.isNotBlank() && label != value) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.textSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                    HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(PillShape)
                .background(if (isPrivate) colors.privateBg else colors.surfaceElevated)
                .border(1.dp, if (isPrivate) colors.privateAccent else colors.hairline, PillShape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.setOmniboxExpanded(false); keyboard?.hide() }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close address bar")
            }
            BasicTextField(
                value = state.addressText,
                onValueChange = viewModel::onAddressChanged,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .padding(horizontal = 6.dp),
                singleLine = true,
                textStyle = TextStyle(fontSize = 15.sp, color = colors.textPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                keyboardActions = KeyboardActions(onGo = {
                    viewModel.submitInput(state.addressText, private = isPrivate)
                    keyboard?.hide()
                }),
                decorationBox = { inner ->
                    if (state.addressText.isEmpty()) {
                        Text("Search or enter address", color = colors.textSecondary, fontSize = 15.sp)
                    }
                    inner()
                }
            )
            IconButton(onClick = {
                clipboard.getText()?.let { viewModel.onAddressChanged(it.text) }
            }, modifier = Modifier.size(44.dp)) {
                Text("Paste", fontSize = 13.sp, color = SpaceAccents.color(accent))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(".com", ".org", "/", "https://", "?).").forEach { token ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(tintAccent(accent, 0.10f, colors.surface))
                        .combinedClickable(onClick = { viewModel.onAddressChanged(state.addressText + token) })
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(token, fontSize = 13.sp, color = colors.textPrimary)
                }
            }
        }
    }
}
