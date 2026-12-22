package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HudAlertRed
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.RajdhaniFontFamily

@Composable
fun QuickAccessCard(
    onFilesClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onBrowserClick: () -> Unit,
    onMediaClick: () -> Unit,
    onMailClick: () -> Unit,
    onShutdownClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ChamferedHudPanel(modifier = modifier.fillMaxWidth()) {
        Column {
            Text(
                text = "QUICK ACCESS",
                style = MaterialTheme.typography.titleSmall,
                color = HudTextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickTile(Icons.Filled.Folder, "Files", "quick_files", onFilesClick, Modifier.weight(1f))
                QuickTile(Icons.Filled.Settings, "Settings", "quick_settings", onSettingsClick, Modifier.weight(1f))
                QuickTile(Icons.Filled.Language, "Browser", "quick_browser", onBrowserClick, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickTile(Icons.Filled.PlayArrow, "Media", "quick_media", onMediaClick, Modifier.weight(1f))
                QuickTile(Icons.Filled.Email, "Mail", "quick_mail", onMailClick, Modifier.weight(1f))
                QuickTile(
                    Icons.Filled.PowerSettingsNew,
                    "Shutdown",
                    "quick_shutdown",
                    onShutdownClick,
                    Modifier.weight(1f),
                    tint = HudAlertRed.copy(alpha = 0.92f)
                )
            }
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color = HudCyanBright
) {
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(8.dp))
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontFamily = RajdhaniFontFamily,
            fontSize = 11.sp,
            color = HudTextPrimary,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
