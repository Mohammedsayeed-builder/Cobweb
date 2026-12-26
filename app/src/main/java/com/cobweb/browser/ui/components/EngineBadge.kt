package com.cobweb.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.search.SearchEngines
import com.cobweb.browser.ui.theme.cobwebPalette

/** Compact search-engine mark used inside the home and editing omniboxes. */
@Composable
fun EngineBadge(
    engineKey: String,
    privateMode: Boolean = false,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val label = SearchEngines.label(engineKey)
    val tint = if (privateMode) colors.privateAccent else colors.accent
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surfaceElevated)
            .border(1.dp, colors.hairline, CircleShape)
            .semantics { contentDescription = "Search engine: $label" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = SearchEngines.badge(engineKey),
            color = tint,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
