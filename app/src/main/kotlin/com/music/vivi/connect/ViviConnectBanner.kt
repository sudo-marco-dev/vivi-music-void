/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.connect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.vivi.R

@Composable
fun ViviConnectBanner(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val connectManager = LocalViviConnectManager.current ?: return
    val isControllingRemote by connectManager.isControllingRemote.collectAsState()
    val remoteDevice by connectManager.connectedRemoteDevice.collectAsState()

    AnimatedVisibility(
        visible = isControllingRemote && remoteDevice != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        val device = remoteDevice ?: return@AnimatedVisibility
        Surface(
            color = Color(0xFF1DB954).copy(alpha = 0.16f),
            contentColor = Color(0xFF1ED760),
            shape = RoundedCornerShape(if (compact) 8.dp else 14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 6.dp),
            ) {
                Icon(
                    painter = painterResource(
                        if (device.deviceType == "DESKTOP") R.drawable.tv else R.drawable.phone_android
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.vivi_connect_playing_on, device.deviceName),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { connectManager.transferPlaybackHere() },
                ) {
                    Text(
                        text = stringResource(R.string.vivi_connect_transfer_here),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1ED760),
                    )
                }
                IconButton(
                    onClick = { connectManager.disconnectRemote() },
                    modifier = Modifier.size(26.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = stringResource(R.string.vivi_connect_disconnect),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}
