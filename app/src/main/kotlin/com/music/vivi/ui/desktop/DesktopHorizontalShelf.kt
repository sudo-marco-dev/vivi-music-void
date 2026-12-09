/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.music.vivi.R
import com.music.vivi.ui.component.PlayingIndicator
import kotlinx.coroutines.launch

@Composable
fun DesktopShelfHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onTitleClick: (() -> Unit)? = null,
    onPlayAllClick: (() -> Unit)? = null,
    canExpand: Boolean = false,
    isExpanded: Boolean = false,
    onToggleExpand: (() -> Unit)? = null,
    showScrollButtons: Boolean = true,
    canScrollBackward: Boolean = false,
    canScrollForward: Boolean = false,
    onScrollBackward: (() -> Unit)? = null,
    onScrollForward: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onTitleClick != null) {
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .desktopHandCursor()
                            .clickable(onClick = onTitleClick)
                            .padding(vertical = 2.dp)
                    } else {
                        Modifier
                    }
                )
        ) {
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onTitleClick != null) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_forward),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (onPlayAllClick != null) {
            OutlinedButton(
                onClick = onPlayAllClick,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(30.dp)
                    .desktopHandCursor()
                    .desktopFocusRing(RoundedCornerShape(16.dp)),
            ) {
                Text(
                    text = stringResource(R.string.play_all),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (canExpand && onToggleExpand != null) {
            TextButton(
                onClick = onToggleExpand,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(30.dp)
                    .desktopHandCursor()
                    .desktopFocusRing(RoundedCornerShape(16.dp)),
            ) {
                Text(
                    text = stringResource(
                        if (isExpanded) R.string.desktop_show_less else R.string.desktop_show_all
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (showScrollButtons && !isExpanded && (canScrollBackward || canScrollForward)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onScrollBackward?.invoke() },
                    enabled = canScrollBackward,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier
                        .size(30.dp)
                        .desktopFocusRing(CircleShape),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.chevron_leftpx),
                        contentDescription = stringResource(R.string.desktop_scroll_left),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = { onScrollForward?.invoke() },
                    enabled = canScrollForward,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier
                        .size(30.dp)
                        .desktopFocusRing(CircleShape),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.chevron_right_px),
                        contentDescription = stringResource(R.string.desktop_scroll_right),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> DesktopHorizontalRowShelf(
    title: String,
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onTitleClick: (() -> Unit)? = null,
    onPlayAllClick: (() -> Unit)? = null,
    allowShowAll: Boolean = items.size > 4,
    listState: LazyListState = rememberLazyListState(),
    itemContent: @Composable (T) -> Unit,
) {
    if (items.isEmpty()) return

    val scope = rememberCoroutineScope()
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    var isExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        DesktopShelfHeader(
            title = title,
            subtitle = subtitle,
            onTitleClick = onTitleClick,
            onPlayAllClick = onPlayAllClick,
            canExpand = allowShowAll && items.size > 4,
            isExpanded = isExpanded,
            onToggleExpand = { isExpanded = !isExpanded },
            showScrollButtons = true,
            canScrollBackward = listState.canScrollBackward,
            canScrollForward = listState.canScrollForward,
            onScrollBackward = {
                scope.launch {
                    val step = (viewportWidthPx * 0.75f).coerceAtLeast(300f)
                    listState.animateScrollBy(-step)
                }
            },
            onScrollForward = {
                scope.launch {
                    val step = (viewportWidthPx * 0.75f).coerceAtLeast(300f)
                    listState.animateScrollBy(step)
                }
            },
        )

        if (isExpanded) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
            ) {
                items.forEach { item ->
                    itemContent(item)
                }
            }
        } else {
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { viewportWidthPx = it.width }
                    .desktopHorizontalWheelScroll(listState),
            ) {
                items(
                    items = items,
                    key = key,
                    contentType = { "shelf_card" },
                ) { item ->
                    itemContent(item)
                }
            }
        }
    }
}

@Composable
fun DesktopHorizontalGridShelf(
    title: String,
    rows: Int,
    gridHeight: Dp,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onTitleClick: (() -> Unit)? = null,
    onPlayAllClick: (() -> Unit)? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    content: LazyGridScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxWidth()) {
        DesktopShelfHeader(
            title = title,
            subtitle = subtitle,
            onTitleClick = onTitleClick,
            onPlayAllClick = onPlayAllClick,
            canExpand = false,
            showScrollButtons = true,
            canScrollBackward = gridState.canScrollBackward,
            canScrollForward = gridState.canScrollForward,
            onScrollBackward = {
                scope.launch {
                    val step = (viewportWidthPx * 0.75f).coerceAtLeast(300f)
                    gridState.animateScrollBy(-step)
                }
            },
            onScrollForward = {
                scope.launch {
                    val step = (viewportWidthPx * 0.75f).coerceAtLeast(300f)
                    gridState.animateScrollBy(step)
                }
            },
        )

        LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(rows),
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeight)
                .onSizeChanged { viewportWidthPx = it.width }
                .desktopHorizontalWheelScroll(gridState),
            content = content,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopMediaCard(
    title: String,
    subtitle: String?,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 172.dp,
    isCircularArtwork: Boolean = false,
    isExplicit: Boolean = false,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
    onPlayClick: (() -> Unit)? = null,
    onContextMenu: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val hoverScale by animateFloatAsState(
        targetValue = if (isHovered) 1.02f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardHoverScale",
    )

    val cardBg = when {
        isActive -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
    }

    val artShape = if (isCircularArtwork) CircleShape else RoundedCornerShape(10.dp)

    Column(
        modifier = modifier
            .width(cardWidth)
            .graphicsLayer {
                scaleX = hoverScale
                scaleY = hoverScale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .hoverable(interactionSource)
            .desktopHandCursor()
            .desktopFocusRing(RoundedCornerShape(12.dp))
            .desktopContextMenu(enabled = onContextMenu != null) {
                onContextMenu?.invoke()
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = { onContextMenu?.invoke() },
            )
            .padding(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            AsyncImage(
                model = rememberSizedImageRequest(thumbnailUrl, cardWidth),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(artShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )

            if (isActive && isPlaying && !isHovered) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(artShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                ) {
                    PlayingIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.height(22.dp),
                    )
                }
            }

            if (onPlayClick != null) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isHovered || isActive,
                    enter = fadeIn() + scaleIn(initialScale = 0.82f),
                    exit = fadeOut() + scaleOut(targetScale = 0.82f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                ) {
                    Surface(
                        onClick = onPlayClick,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(44.dp)
                            .desktopHandCursor(),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(
                                    if (isActive && isPlaying) R.drawable.pause else R.drawable.play
                                ),
                                contentDescription = stringResource(R.string.play),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(2.dp))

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
            Text(
                text = subtitle.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopSpeedDialCard(
    title: String,
    thumbnailUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCircularArtwork: Boolean = false,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
    onPlayClick: (() -> Unit)? = null,
    onContextMenu: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val containerColor = when {
        isActive -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .hoverable(interactionSource)
            .desktopHandCursor()
            .desktopFocusRing(RoundedCornerShape(8.dp))
            .desktopContextMenu(enabled = onContextMenu != null) {
                onContextMenu?.invoke()
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = { onContextMenu?.invoke() },
            ),
    ) {
        AsyncImage(
            model = rememberSizedImageRequest(thumbnailUrl, 58.dp),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(58.dp)
                .then(
                    if (isCircularArtwork) Modifier.padding(6.dp).clip(CircleShape)
                    else Modifier
                )
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )

        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        )

        if (onPlayClick != null) {
            AnimatedVisibility(
                visible = isHovered || (isActive && isPlaying),
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier.padding(end = 10.dp),
            ) {
                Surface(
                    onClick = onPlayClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(36.dp)
                        .desktopHandCursor(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(
                                if (isActive && isPlaying) R.drawable.pause else R.drawable.play
                            ),
                            contentDescription = stringResource(R.string.play),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
