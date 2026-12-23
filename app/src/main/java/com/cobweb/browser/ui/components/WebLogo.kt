package com.cobweb.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cobweb.browser.R
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.tintAccent

/** The 🕸️ Cobweb spiderweb mark, tinted to the surrounding ink. */
@Composable
fun WebLogo(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    contentDescription: String? = "Cobweb"
) {
    Icon(
        painter = painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint
    )
}

/** Search's signature letter-badge fallback when a site has no favicon. */
@Composable
fun LetterBadge(
    host: String,
    spaceColorHex: String,
    surface: Color,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val letter = host.trim().removePrefix("www.").take(1).uppercase().ifEmpty { "?" }
    val tint = tintAccent(spaceColorHex, 0.12f, surface)
    Box(
        modifier = modifier
            .size(size)
            .background(tint, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Text(
            text = letter,
            color = SpaceAccents.color(spaceColorHex),
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium
        )
    }
}
