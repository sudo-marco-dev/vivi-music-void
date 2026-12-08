/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.music.vivi.R
import com.music.vivi.ui.component.PlayingIndicator
import com.music.vivi.ui.desktop.desktopContextMenu
import com.music.vivi.ui.desktop.desktopFocusRing
import com.music.vivi.ui.desktop.desktopHandCursor
import com.music.vivi.utils.makeTimeString

@Composable
fun DesktopTrackTableHeader(
    showAlbumColumn: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = "#",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(40.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.desktop_col_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(if (showAlbumColumn) 0.52f else 1f),
            )
            if (showAlbumColumn) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.desktop_col_album),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.30f),
                )
            }
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.width(124.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.timer),
                    contentDescription = stringResource(R.string.desktop_col_duration),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
        Spacer(Modifier.height(4.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopTrackRow(
    index: Int,
    title: String,
    artists: List<Pair<String?, String>>,
    durationSec: Int?,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailUrl: String? = null,
    showThumbnail: Boolean = true,
    album: Pair<String?, String>? = null,
    showAlbumColumn: Boolean = true,
    isExplicit: Boolean = false,
    isLiked: Boolean = false,
    onToggleLike: (() -> Unit)? = null,
    isDownloaded: Boolean = false,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    inSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onSelectChange: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val rowBg = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        isActive -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.52f)
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.68f)
        else -> Color.Transparent
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 1.dp)
            .height(56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(rowBg)
            .hoverable(interactionSource)
            .desktopHandCursor()
            .desktopFocusRing(RoundedCornerShape(8.dp))
            .desktopContextMenu(onContextMenu = onMoreClick)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (inSelectMode) {
                        onSelectChange?.invoke(!isSelected)
                    } else {
                        onClick()
                    }
                },
                onLongClick = onMoreClick,
            )
            .padding(horizontal = 12.dp),
    ) {
        // # / Play / Pause / Selection Checkbox
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.width(40.dp),
        ) {
            when {
                inSelectMode -> {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = onSelectChange,
                    )
                }
                isHovered -> {
                    Icon(
                        painter = painterResource(
                            if (isActive && isPlaying) R.drawable.pause else R.drawable.play
                        ),
                        contentDescription = stringResource(R.string.play),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
                isActive && isPlaying -> {
                    PlayingIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.height(16.dp),
                    )
                }
                else -> {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        // Title + Thumbnail + Artists
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(if (showAlbumColumn) 0.52f else 1f),
        ) {
            if (showThumbnail) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(thumbnailUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isExplicit) {
                        Icon(
                            painter = painterResource(R.drawable.explicit),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (isDownloaded) {
                        Icon(
                            painter = painterResource(R.drawable.offline),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        artists.forEachIndexed { idx, (artistId, artistName) ->
                            if (idx > 0) {
                                Text(
                                    text = ", ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = artistName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.then(
                                    if (!artistId.isNullOrBlank() && onArtistClick != null) {
                                        Modifier
                                            .desktopHandCursor()
                                            .clickable { onArtistClick(artistId) }
                                    } else Modifier
                                ),
                            )
                        }
                    }
                }
            }
        }

        // Optional Album column
        if (showAlbumColumn) {
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(0.30f)) {
                if (album != null && album.second.isNotBlank()) {
                    Text(
                        text = album.second,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.then(
                            if (!album.first.isNullOrBlank() && onAlbumClick != null) {
                                Modifier
                                    .desktopHandCursor()
                                    .clickable { onAlbumClick(album.first!!) }
                            } else Modifier
                        ),
                    )
                }
            }
        }

        // Like + Duration + More
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.width(124.dp),
        ) {
            if (onToggleLike != null && (isHovered || isLiked)) {
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier
                        .size(28.dp)
                        .desktopHandCursor()
                        .desktopFocusRing(CircleShape),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isLiked) R.drawable.favorite else R.drawable.favorite_border
                        ),
                        contentDescription = null,
                        tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = if (durationSec != null && durationSec > 0) {
                    makeTimeString(durationSec * 1000L)
                } else {
                    "—:—"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(44.dp),
            )

            Spacer(Modifier.width(4.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(30.dp),
            ) {
                if (isHovered || isActive) {
                    IconButton(
                        onClick = onMoreClick,
                        modifier = Modifier
                            .size(28.dp)
                            .desktopHandCursor()
                            .desktopFocusRing(CircleShape),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_horiz),
                            contentDescription = stringResource(R.string.more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
