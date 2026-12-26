package com.cobweb.browser.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.core.content.ContextCompat

/**
 * App-wide runtime permissions used by web pages. WebView asks the OS only when a
 * site requests a capability; users can review/revoke from here or system Settings.
 */
@Composable
fun AppPermissionsList(modifier: Modifier = Modifier) {
    val colors = cobwebPalette
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshTick++
    }
    // Reading refreshTick keeps permission checks fresh after the OS dialog closes.
    val camera = remember(refreshTick) { granted(context, Manifest.permission.CAMERA) }
    val microphone = remember(refreshTick) { granted(context, Manifest.permission.RECORD_AUDIO) }
    val location = remember(refreshTick) {
        granted(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    Column(modifier.fillMaxWidth()) {
        PermissionRow(
            icon = Icons.Default.CameraAlt,
            title = "Camera",
            subtitle = if (camera) "Allowed for all sites" else "Ask when a site requests camera",
            granted = camera,
            onAllow = { launcher.launch(arrayOf(Manifest.permission.CAMERA)) }
        )
        PermissionDivider()
        PermissionRow(
            icon = Icons.Default.Mic,
            title = "Microphone",
            subtitle = if (microphone) "Allowed for all sites" else "Ask when a site requests microphone",
            granted = microphone,
            onAllow = { launcher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) }
        )
        PermissionDivider()
        PermissionRow(
            icon = Icons.Default.LocationOn,
            title = "Location",
            subtitle = if (location) "Allowed for all sites" else "Ask when a site requests location",
            granted = location,
            onAllow = {
                launcher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        )
        PermissionDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    runCatching { context.startActivity(intent) }
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Open system settings", style = CobwebText.rowTitle, color = colors.textPrimary)
                Text("Review or revoke Cobweb permissions", style = CobwebText.rowSubtitle, color = colors.textSecondary)
            }
            Text("›", color = colors.textMuted, fontWeight = FontWeight.Medium)
        }
    }
}

private fun granted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onAllow: () -> Unit
) {
    val colors = cobwebPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = CobwebText.rowTitle, color = colors.textPrimary)
            Text(subtitle, style = CobwebText.rowSubtitle, color = colors.textSecondary)
        }
        if (granted) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .heightIn(min = 32.dp)
                    .border(1.dp, colors.success.copy(alpha = 0.5f), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Allowed", style = CobwebText.rowSubtitle, color = colors.success, fontWeight = FontWeight.Medium)
            }
        } else {
            TextButton(onClick = onAllow, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Allow", style = CobwebText.rowSubtitle, color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PermissionDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(cobwebPalette.hairline))
}
