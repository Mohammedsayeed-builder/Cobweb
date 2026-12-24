package com.cobweb.browser.ui.tabs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.ui.theme.SheetTopShape
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.tintAccent

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpacesSheet(state: UiState, viewModel: BrowserViewModel, modifier: Modifier = Modifier) {
    val colors = cobwebPalette
    var name by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf(SpaceAccents.INDIGO) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SheetTopShape)
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text("Spaces", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        Spacer(Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.height(180.dp)) {
            items(state.spaces, key = { it.id }) { space ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .combinedClickable { viewModel.switchSpace(space.id) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(SpaceAccents.color(space.colorHex)))
                    Spacer(Modifier.width(10.dp))
                    Text(space.name, fontSize = 15.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                    if (state.spaces.size > 1) {
                        Text(
                            "Delete", fontSize = 13.sp, color = colors.danger,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(onClick = { viewModel.deleteSpace(space.id) })
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }
                }
                HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("New Space name", fontSize = 13.sp) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SpaceAccents.entries.forEach { (_, hex) ->
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tintAccent(hex, if (hex == colorHex) 0.35f else 0.14f, colors.surface))
                        .combinedClickable { colorHex = hex },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(50)).background(SpaceAccents.color(hex)))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Create Space",
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(tintAccent(colorHex, 0.16f, colors.surface))
                .combinedClickable {
                    if (name.isNotBlank()) {
                        viewModel.createSpace(name, colorHex)
                        name = ""
                    }
                }
                .padding(vertical = 14.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
