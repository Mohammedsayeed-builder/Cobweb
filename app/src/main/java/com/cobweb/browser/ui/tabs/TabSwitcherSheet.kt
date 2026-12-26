package com.cobweb.browser.ui.tabs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.components.LetterBadge
import com.cobweb.browser.ui.theme.CardShape
import com.cobweb.browser.ui.theme.ChipShape
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.cobwebPalette
import com.cobweb.browser.ui.theme.cobwebReducedMotion
import com.cobweb.browser.ui.theme.tintAccent
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabSwitcherSheet(
    state: UiState,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    var filter by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var showPrivate by remember { mutableStateOf(state.tabs.firstOrNull { it.id == state.activeTabId }?.isPrivate == true) }
    val filterFocus = remember { FocusRequester() }
    val space = state.spaces.firstOrNull { it.id == state.activeSpaceId }
    val accent = space?.colorHex ?: SpaceAccents.GRAPHITE
    val activeColor = if (showPrivate) colors.privateAccent else SpaceAccents.color(accent)
    val visible = state.tabs
        .filter { it.isPrivate == showPrivate && (showPrivate || it.spaceId == state.activeSpaceId) }
        .filter { tab ->
            filter.isBlank() || tab.title.contains(filter, true) || tab.url.contains(filter, true)
        }
        .sortedWith(compareBy<TabEntity>({ !it.isPinned }, { it.sortOrder }))
    val playingTabs = state.tabs.filter { it.id in state.playingTabs }
    val selectionMode = state.selectedTabIds.isNotEmpty()
    val reducedMotion = cobwebReducedMotion

    LaunchedEffect(searching) {
        if (searching) runCatching { filterFocus.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Header: active Space (tappable) + What's Playing + search toggle, or selection bar
        if (selectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.selectedTabIds.size} selected",
                    style = CobwebText.pageTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                SheetTextAction(
                    label = "Select all",
                    enabled = visible.isNotEmpty(),
                    accent = activeColor
                ) {
                    viewModel.setTabSelection(visible.map { it.id }.toSet())
                }
                SheetTextAction(label = "Clear", accent = activeColor) {
                    viewModel.clearTabSelection()
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(ChipShape)
                        .combinedClickable(onClick = { viewModel.setSheet(SheetState.Spaces) }),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (showPrivate) colors.privateAccent else SpaceAccents.color(accent))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (showPrivate) "Private" else (space?.name ?: "Tabs"),
                        style = CobwebText.pageTitle,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Switch Space", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
                if (playingTabs.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .combinedClickable(onClick = { playingTabs.firstOrNull()?.let { viewModel.activateTab(it.id) } }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Headphones, contentDescription = "What's playing", tint = colors.accent, modifier = Modifier.size(20.dp))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .combinedClickable(onClick = {
                            searching = !searching
                            if (!searching) filter = ""
                        }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Search, contentDescription = if (searching) "Close tab search" else "Search tabs", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .combinedClickable(onClick = {
                            val next = if (state.tabViewMode == "grid") "list" else "grid"
                            viewModel.updatePrefs { it.copy(tabViewMode = next) }
                        }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (state.tabViewMode == "grid") Icons.Default.List else Icons.Default.GridView,
                        contentDescription = if (state.tabViewMode == "grid") "Switch to list" else "Switch to grid",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (playingTabs.isNotEmpty()) {
            val playing = playingTabs.first()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(ChipShape)
                    .background(colors.surfaceElevated)
                    .combinedClickable(onClick = {
                        viewModel.activateTab(playing.id)
                    })
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Headphones, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Playing · ${playing.title.ifBlank { UrlClassifier.displayDomain(playing.url) }}",
                    style = CobwebText.rowSubtitle,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .combinedClickable(onClick = { viewModel.pauseMediaForTab(playing.id) }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Pause, contentDescription = "Pause media in ${playing.title.ifBlank { "tab" }}", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (searching) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .height(48.dp)
                    .clip(ChipShape)
                    .background(colors.surfaceElevated)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    cursorBrush = SolidColor(activeColor),
                    textStyle = TextStyle(fontSize = 15.sp, color = colors.textPrimary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.weight(1f).focusRequester(filterFocus),
                    decorationBox = { inner ->
                        if (filter.isEmpty()) Text("Search open tabs", style = CobwebText.rowTitle, color = colors.textMuted)
                        inner()
                    }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (visible.isEmpty()) {
            Box(
                Modifier.fillMaxWidth().height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (showPrivate) "No private tabs" else "No tabs in this Space",
                    style = CobwebText.rowTitle,
                    color = colors.textMuted
                )
            }
        } else if (state.tabViewMode == "grid") {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = when {
                    maxWidth >= 720.dp -> 4
                    maxWidth >= 480.dp -> 3
                    else -> 2
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visible, key = { it.id }, contentType = { "tab" }) { tab ->
                        TabCard(
                            tab = tab,
                            active = state.activeTabId == tab.id,
                            accentHex = if (tab.isPrivate) null else accent,
                            privateMode = tab.isPrivate,
                            state = state,
                            viewModel = viewModel,
                            large = false
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visible, key = { it.id }, contentType = { "tab" }) { tab ->
                    TabCard(
                        tab = tab,
                        active = state.activeTabId == tab.id,
                        accentHex = if (tab.isPrivate) null else accent,
                        privateMode = tab.isPrivate,
                        state = state,
                        viewModel = viewModel,
                        large = true
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (selectionMode) {
            val selectedTabs = state.tabs.filter { it.id in state.selectedTabIds }
            val allPinned = selectedTabs.isNotEmpty() && selectedTabs.all { it.isPinned }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(ChipShape)
                        .background(colors.surfaceElevated)
                        .combinedClickable(onClick = {
                            viewModel.setTabsPinned(state.selectedTabIds, !allPinned)
                        }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (allPinned) "Unpin selected" else "Pin selected",
                        style = CobwebText.rowSubtitle,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(ChipShape)
                        .background(colors.surfaceElevated)
                        .combinedClickable(onClick = { viewModel.closeTabs(state.selectedTabIds) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Close (${state.selectedTabIds.size})",
                        style = CobwebText.rowSubtitle,
                        color = colors.danger,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            // Single clean bottom control bar: Spaces | Normal/Private | + New Tab
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(ChipShape)
                        .background(colors.surfaceElevated)
                        .combinedClickable(onClick = { viewModel.setSheet(SheetState.Spaces) }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.GridView, contentDescription = "Spaces", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(ChipShape)
                        .background(colors.surfaceElevated)
                        .padding(3.dp)
                ) {
                    val normalBg by animateColorAsState(
                        if (!showPrivate) colors.surface else Color.Transparent,
                        animationSpec = if (reducedMotion) snap() else tween(180),
                        label = "normalBg"
                    )
                    val privateBg by animateColorAsState(
                        if (showPrivate) tintAccent(SpaceAccents.INDIGO, 0.24f, colors.surface) else Color.Transparent,
                        animationSpec = if (reducedMotion) snap() else tween(180),
                        label = "privateBg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(normalBg)
                            .combinedClickable(onClick = {
                            showPrivate = false
                            viewModel.clearTabSelection()
                        }),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Normal", style = CobwebText.rowSubtitle, color = if (!showPrivate) colors.textPrimary else colors.textSecondary, fontWeight = if (!showPrivate) FontWeight.SemiBold else FontWeight.Normal)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(privateBg)
                            .combinedClickable(onClick = {
                            showPrivate = true
                            viewModel.clearTabSelection()
                        }),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Private", style = CobwebText.rowSubtitle, color = if (showPrivate) colors.privateAccent else colors.textSecondary, fontWeight = if (showPrivate) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }

                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (showPrivate) colors.privateAccent else colors.accent)
                        .combinedClickable(onClick = { viewModel.newTab(showPrivate) })
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "New tab",
                        tint = if (showPrivate) Color(0xFF141219) else colors.onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "New Tab",
                        style = CobwebText.rowSubtitle,
                        color = if (showPrivate) Color(0xFF141219) else colors.onAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SheetTextAction(
    label: String,
    accent: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = cobwebPalette
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(ChipShape)
            .combinedClickable(onClick = { if (enabled) onClick() })
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = CobwebText.rowSubtitle,
            color = if (enabled) accent else colors.textMuted,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabCard(
    tab: TabEntity,
    active: Boolean,
    accentHex: String?,
    privateMode: Boolean,
    state: UiState,
    viewModel: BrowserViewModel,
    large: Boolean
) {
    val colors = cobwebPalette
    val selectionMode = state.selectedTabIds.isNotEmpty()
    val isSelected = tab.id in state.selectedTabIds
    val reducedMotion = cobwebReducedMotion
    val scope = rememberCoroutineScope()
    val offsetX = remember(tab.id) { Animatable(0f) }
    val thresholdPx = with(LocalDensity.current) { 96.dp.toPx() }
    val cardAccent = if (privateMode) colors.privateAccent else SpaceAccents.color(accentHex ?: SpaceAccents.GRAPHITE)
    val host = UrlClassifier.displayDomain(tab.url)
    val thumbnailFile = tab.thumbnailPath?.let { File(it) }?.takeIf { it.exists() && !privateMode }
    val thumbnailBitmap = remember(tab.thumbnailPath, privateMode) {
        thumbnailFile?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
    }
    val sleeping = tab.id !in state.awakeTabIds &&
        (tab.thumbnailPath != null || tab.url == BrowserViewModel.NEW_TAB_URL || !active)
    val borderColor = when {
        isSelected -> cardAccent
        active && privateMode -> colors.privateAccent
        active -> SpaceAccents.color(accentHex ?: SpaceAccents.GRAPHITE)
        privateMode -> colors.privateAccent.copy(alpha = 0.35f)
        else -> colors.hairline
    }
    val favicon = state.favicons[host]
    val title = tab.title.ifBlank { host.ifBlank { "New tab" } }
    val swipeModifier = if (selectionMode) Modifier else Modifier.pointerInput(tab.id, thresholdPx) {
        detectHorizontalDragGestures(
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
            },
            onDragEnd = {
                val cardWidth = size.width.toFloat()
                scope.launch {
                    if (abs(offsetX.value) > thresholdPx) {
                        val target = if (offsetX.value > 0f) cardWidth else -cardWidth
                        if (!reducedMotion) runCatching { offsetX.animateTo(target, tween(140)) }
                        viewModel.closeTab(tab.id)
                        runCatching { offsetX.snapTo(0f) }
                    } else {
                        offsetX.animateTo(0f, if (reducedMotion) snap() else spring())
                    }
                }
            },
            onDragCancel = {
                scope.launch { offsetX.animateTo(0f, if (reducedMotion) snap() else spring()) }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!large) Modifier.aspectRatio(0.78f) else Modifier.height(168.dp))
            .graphicsLayer { translationX = offsetX.value }
            .clip(CardShape)
            .background(colors.surface)
            .border(if (isSelected) 2.dp else if (active) 1.5.dp else 1.dp, borderColor, CardShape)
            .then(swipeModifier)
            .combinedClickable(
                onClick = {
                    if (selectionMode) viewModel.toggleTabSelection(tab.id)
                    else viewModel.activateTab(tab.id)
                },
                onLongClick = { viewModel.toggleTabSelection(tab.id) }
            )
            .then(if (selectionMode) Modifier.semantics { selected = isSelected } else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(if (active) colors.surfaceElevated else colors.surface)
                .padding(start = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (favicon != null) {
                Image(
                    bitmap = remember(favicon) { favicon.asImageBitmap() },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp).clip(RoundedCornerShape(4.dp))
                )
            } else {
                LetterBadge(
                    host = host.ifBlank { title },
                    spaceColorHex = accentHex ?: SpaceAccents.INDIGO,
                    surface = colors.surface,
                    size = 20.dp
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                title,
                style = CobwebText.rowSubtitle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) cardAccent else colors.surfaceElevated)
                        .border(1.dp, if (isSelected) cardAccent else colors.hairline, RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Text(
                            "✓",
                            fontSize = 12.sp,
                            color = if (privateMode) Color(0xFF141219) else colors.onAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .combinedClickable(onClick = { viewModel.closeTab(tab.id) }),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close ${title}", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(if (privateMode) colors.privateBg else colors.surfaceElevated)
                .alpha(if (sleeping) 0.62f else 1f),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnailBitmap != null) {
                Image(
                    bitmap = remember(thumbnailBitmap) { thumbnailBitmap.asImageBitmap() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.6f)
                )
            } else {
                LetterBadge(host.ifBlank { title }, accentHex ?: SpaceAccents.INDIGO, colors.surface, size = 48.dp)
            }
            if (sleeping) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface.copy(alpha = 0.85f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("☾", fontSize = 11.sp, color = colors.textSecondary)
                }
            }
        }
    }
}
