@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobweb.browser.ui.tabs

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.cobwebPalette
import com.cobweb.browser.ui.theme.tintAccent

@Composable
fun SpacesSheet(state: UiState, viewModel: BrowserViewModel, modifier: Modifier = Modifier) {
    val colors = cobwebPalette
    var name by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf(SpaceAccents.INDIGO) }

    fun create() {
        val clean = name.trim()
        if (clean.isNotBlank()) {
            viewModel.createSpace(clean, colorHex)
            name = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 24.dp)
    ) {
        Text(
            text = "Spaces",
            style = CobwebText.displayTitle,
            color = colors.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Keep work, personal, and projects apart.",
            style = CobwebText.rowSubtitle,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(16.dp))

        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 236.dp)) {
            items(state.spaces, key = { it.id }) { space ->
                val count = state.tabs.count { it.spaceId == space.id && !it.isPrivate }
                val active = space.id == state.activeSpaceId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .combinedClickable(
                            onClickLabel = "Switch to ${space.name}",
                            onClick = { viewModel.switchSpace(space.id) }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(SpaceAccents.color(space.colorHex))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = space.name,
                            style = CobwebText.rowTitle,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (count == 1) "1 tab" else "$count tabs",
                            style = CobwebText.rowSubtitle,
                            color = colors.textMuted
                        )
                    }
                    if (active) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Active Space",
                            tint = colors.success,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    if (state.spaces.size > 1) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .width(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .semantics {
                                    contentDescription = "Delete ${space.name}"
                                    role = Role.Button
                                }
                                .combinedClickable(onClick = { viewModel.deleteSpace(space.id) }),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Delete",
                                style = CobwebText.rowSubtitle,
                                color = colors.danger,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.hairline, thickness = 1.dp)
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            text = "NEW SPACE",
            style = CobwebText.sectionLabel,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.hairline, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = name,
                onValueChange = { if (it.length <= 32) name = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 15.sp, color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { create() }),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (name.isEmpty()) {
                        Text(
                            text = "Space name",
                            style = CobwebText.rowTitle,
                            color = colors.textMuted
                        )
                    }
                    inner()
                }
            )
        }

        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SpaceAccents.entries.chunked(4).forEach { rowEntries ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rowEntries.forEach { (label, hex) ->
                        val selected = hex == colorHex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tintAccent(hex, if (selected) 0.16f else 0.05f, colors.surface))
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) SpaceAccents.color(hex) else colors.hairline,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .semantics {
                                    contentDescription = "$label accent${if (selected) ", selected" else ""}"
                                    role = Role.Button
                                }
                                .combinedClickable(onClick = { colorHex = hex }),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 20.dp else 16.dp)
                                    .clip(CircleShape)
                                    .background(SpaceAccents.color(hex))
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        val canCreate = name.isNotBlank()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (canCreate) colors.accent else colors.surfaceElevated)
                .semantics {
                    contentDescription = "Create Space"
                    role = Role.Button
                }
                .combinedClickable(enabled = canCreate, onClick = { create() }),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Create Space",
                style = CobwebText.rowTitle,
                color = if (canCreate) colors.onAccent else colors.textMuted,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
