/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.ui.desktop.LocalIsDesktopMode
import com.music.vivi.ui.desktop.desktopHandCursor
import com.music.vivi.viewmodels.DaylistViewModel

@Composable
fun DaylistCard(
    onOpenDaylist: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DaylistViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val isDesktop = LocalIsDesktopMode.current

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val gradientBrush = remember(state.gradientColors) {
        Brush.linearGradient(colors = state.gradientColors)
    }

    val collageThumbs = remember(state.tracks) {
        state.tracks.map { it.thumbnailUrl }.distinct().take(3)
    }

    Surface(
        shape = RoundedCornerShape(if (isDesktop) 16.dp else 22.dp),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val scale = if (isDesktop && isHovered) 1.01f else 1.0f
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(if (isDesktop) 16.dp else 22.dp))
            .background(gradientBrush)
            .hoverable(interactionSource)
            .then(if (isDesktop) Modifier.desktopHandCursor() else Modifier)
            .clickable(onClick = onOpenDaylist),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = if (isDesktop) 18.dp else 16.dp),
        ) {
            // Left: mini stacked artwork collage
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.width(88.dp).height(64.dp),
            ) {
                if (collageThumbs.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.16f)),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.sparks),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                } else {
                    collageThumbs.forEachIndexed { idx, url ->
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .padding(start = (idx * 14).dp)
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.25f)),
                        )
                    }
                }
            }

            // Center: daylist label, playful vibe title, slot + next update countdown
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.22f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.sparks),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.daylist_title),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }

                    if (state.slotDisplayName.isNotBlank() && state.nextUpdateTime.isNotBlank()) {
                        Text(
                            text = stringResource(
                                R.string.daylist_subtitle_format,
                                state.slotDisplayName,
                                state.nextUpdateTime,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = state.vibeTitle.ifBlank { stringResource(R.string.daylist_your_daylist) },
                    style = if (isDesktop) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (state.tags.isNotEmpty()) {
                    Text(
                        text = state.tags.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Right: quick play button
            Surface(
                onClick = {
                    val pc = playerConnection
                    if (pc != null && state.tracks.isNotEmpty()) {
                        viewModel.playDaylist(pc, 0)
                    } else {
                        onOpenDaylist()
                    }
                },
                shape = CircleShape,
                color = Color.White,
                contentColor = Color.Black,
                modifier = Modifier
                    .size(44.dp)
                    .then(if (isDesktop) Modifier.desktopHandCursor() else Modifier),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.isLoading && state.tracks.isEmpty()) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = Color.Black,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.play),
                            contentDescription = stringResource(R.string.play),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
