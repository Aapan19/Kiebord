package com.codepotro.borno.feature.ime.ui.clipboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.feature.ime.clipboard.ClipboardEntry
import com.codepotro.borno.feature.ime.clipboard.ClipboardScrollPositionStore
import com.codepotro.borno.theme.KiebordTheme
import com.codepotro.borno.theme.ThemeColorUtils
import java.io.File
import com.codepotro.borno.theme.effectivePanelForeground
import com.codepotro.borno.theme.effectiveToolbarChipBackground
import com.codepotro.borno.theme.effectiveToolbarChipForeground

private enum class ClipboardFilter {
    ALL,
    PINNED
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClipboardPanelView(
    clips: List<ClipboardEntry>,
    onClipClick: (ClipboardEntry) -> Unit,
    onTogglePin: (ClipboardEntry) -> Unit,
    onDeleteClip: (ClipboardEntry) -> Unit,
    onEditClip: (ClipboardEntry) -> Unit = {},
    onClearAll: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    height: Dp,
    modifier: Modifier = Modifier,
    onSyncRequest: (() -> Unit)? = null,
    scrollPositionStore: ClipboardScrollPositionStore = ClipboardScrollPositionStore.Default,
    imageFile: (ClipboardEntry) -> File? = { null },
    hasImageAccess: Boolean = true,
    onRequestImageAccess: () -> Unit = {}
) {
    LaunchedEffect(Unit) {
        onSyncRequest?.invoke()
    }

    val colorScheme = KiebordTheme.colorScheme
    var currentFilter by remember { mutableStateOf(ClipboardFilter.ALL) }
    var previewEntry by remember { mutableStateOf<ClipboardEntry?>(null) }

    val pinnedClips = clips.filter { it.isPinned }
    val recentClips = clips.filter { !it.isPinned }.sortedByDescending { it.timestamp }

    val hasBackdrop = colorScheme.themeSpec?.background?.image != null || colorScheme.themeSpec?.background?.gradient != null
    val panelBg = if (hasBackdrop) Color.Transparent else colorScheme.containerBackground
    val panelFg = colorScheme.effectivePanelForeground
    val surfaceCardBg = colorScheme.effectiveToolbarChipBackground
    val surfaceCardFg = colorScheme.effectiveToolbarChipForeground
    val surfaceCardBorder = surfaceCardFg.copy(alpha = 0.16f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(panelBg)
    ) {
        val isCompact = maxWidth < 310.dp
        val isVeryCompact = maxWidth < 260.dp
        val outerHorizontalPadding = if (isCompact) 6.dp else 8.dp
        val headerBackSize = if (isCompact) 30.dp else 34.dp
        val headerEditSize = if (isCompact) 32.dp else 36.dp
        val headerTitleSize = if (isVeryCompact) 13.sp else if (isCompact) 14.sp else 16.sp
        val pillHorizontalPadding = if (isVeryCompact) 6.dp else if (isCompact) 7.dp else 10.dp
        val pillFontSize = if (isCompact) 11.sp else 12.sp
        val gridSpacing = if (isCompact) 6.dp else 8.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = outerHorizontalPadding)
                .padding(bottom = 4.dp)
        ) {
            // 1. Header: Back button | "Clipboard" | Pin/Recent toggle group btn | Edit btn
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back button
                Box(
                    modifier = Modifier
                        .size(headerBackSize)
                        .clip(CircleShape)
                        .background(
                            if (ThemeColorUtils.isColorDark(colorScheme.containerBackground)) {
                                Color(0x22FFFFFF)
                            } else {
                                panelFg.copy(alpha = 0.11f)
                            }
                        )
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = panelFg,
                        modifier = Modifier.size(if (isCompact) 18.dp else 20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(if (isCompact) 6.dp else 10.dp))

                Text(
                    text = "Clipboard",
                    color = panelFg,
                    fontSize = headerTitleSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 8.dp))

                val activeSegmentFg = ThemeColorUtils.ensureContrast(
                    foreground = if (colorScheme.accentForeground != Color.Unspecified) {
                        colorScheme.accentForeground
                    } else {
                        colorScheme.actionKeyForeground
                    },
                    background = colorScheme.accentColor,
                    minContrast = 4.5f
                )

                // Pin / Recent toggle group button (fully rounded pill)
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(surfaceCardBg)
                        .border(BorderStroke(1.dp, surfaceCardBorder), CircleShape)
                        .padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // All segment
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (currentFilter == ClipboardFilter.ALL) colorScheme.accentColor else Color.Transparent
                            )
                            .clickable { currentFilter = ClipboardFilter.ALL }
                            .padding(horizontal = pillHorizontalPadding, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "All",
                            fontSize = pillFontSize,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            color = if (currentFilter == ClipboardFilter.ALL) activeSegmentFg else surfaceCardFg.copy(alpha = 0.78f)
                        )
                    }

                    // Pinned segment
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (currentFilter == ClipboardFilter.PINNED) colorScheme.accentColor else Color.Transparent
                            )
                            .clickable { currentFilter = ClipboardFilter.PINNED }
                            .padding(horizontal = pillHorizontalPadding, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (!isVeryCompact) {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = if (currentFilter == ClipboardFilter.PINNED) activeSegmentFg else surfaceCardFg.copy(alpha = 0.78f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = "Pinned",
                                fontSize = pillFontSize,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                color = if (currentFilter == ClipboardFilter.PINNED) activeSegmentFg else surfaceCardFg.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 8.dp))

                // Edit button (launches settings view)
                Box(
                    modifier = Modifier
                        .size(headerEditSize)
                        .clip(CircleShape)
                        .background(
                            if (ThemeColorUtils.isColorDark(colorScheme.containerBackground)) {
                                Color(0x22FFFFFF)
                            } else {
                                panelFg.copy(alpha = 0.11f)
                            }
                        )
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Clipboard settings",
                        tint = panelFg,
                        modifier = Modifier.size(if (isCompact) 16.dp else 18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (!hasImageAccess) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colorScheme.keyBackground)
                        .clickable(onClick = onRequestImageAccess)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Allow photo access to show your screenshots here",
                        color = colorScheme.keyForeground.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Allow",
                        color = colorScheme.accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 2. Main Content: 2-column Staggered Grid (Recent above Pinned)
            if (clips.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Copied text and screenshots will appear here",
                        color = panelFg.copy(alpha = 0.55f),
                        fontSize = 14.sp
                    )
                }
            } else if (currentFilter == ClipboardFilter.PINNED && pinnedClips.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No pinned clips yet",
                        color = panelFg.copy(alpha = 0.55f),
                        fontSize = 14.sp
                    )
                }
            } else {
                key(currentFilter) {
                    val filterKey = if (currentFilter == ClipboardFilter.PINNED) {
                        ClipboardScrollPositionStore.FILTER_PINNED
                    } else {
                        ClipboardScrollPositionStore.FILTER_ALL
                    }
                    val totalGridItems = ClipboardScrollPositionStore.computeGridItemCount(
                        showRecentSection = currentFilter == ClipboardFilter.ALL,
                        recentCount = recentClips.size,
                        pinnedCount = pinnedClips.size
                    )
                    val initialPosition = remember(filterKey, scrollPositionStore) {
                        scrollPositionStore.resolveForItemCount(filterKey, totalGridItems)
                    }
                    val gridState = rememberLazyStaggeredGridState(
                        initialFirstVisibleItemIndex = initialPosition.firstVisibleItemIndex,
                        initialFirstVisibleItemScrollOffset = initialPosition.firstVisibleItemScrollOffset
                    )

                    LaunchedEffect(gridState, filterKey, scrollPositionStore) {
                        snapshotFlow {
                            gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                        }.collect { (index, offset) ->
                            scrollPositionStore.save(filterKey, index, offset)
                        }
                    }

                    DisposableEffect(gridState, filterKey, scrollPositionStore) {
                        onDispose {
                            scrollPositionStore.save(
                                filterKey,
                                gridState.firstVisibleItemIndex,
                                gridState.firstVisibleItemScrollOffset
                            )
                        }
                    }

                    LazyVerticalStaggeredGrid(
                        state = gridState,
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                        verticalItemSpacing = gridSpacing,
                        contentPadding = PaddingValues(bottom = 8.dp, top = 2.dp)
                    ) {
                        // Recent section FIRST (above)
                        if (currentFilter == ClipboardFilter.ALL && recentClips.isNotEmpty()) {
                            item(key = "header_recent", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    text = "Recent",
                                    color = panelFg.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp)
                                )
                            }
                            items(recentClips, key = { it.id }) { entry ->
                                ClipboardCard(
                                    entry = entry,
                                    onClick = { onClipClick(entry) },
                                    onLongClick = { previewEntry = entry },
                                    onTogglePin = { onTogglePin(entry) },
                                    imageFile = imageFile(entry),
                                    isCompact = isCompact
                                )
                            }
                        }

                        // Pinned section SECOND (below)
                        if (pinnedClips.isNotEmpty()) {
                            item(key = "header_pinned", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    text = "Pinned",
                                    color = colorScheme.accentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                                )
                            }
                            items(pinnedClips, key = { it.id }) { entry ->
                                ClipboardCard(
                                    entry = entry,
                                    onClick = { onClipClick(entry) },
                                    onLongClick = { previewEntry = entry },
                                    onTogglePin = { onTogglePin(entry) },
                                    imageFile = imageFile(entry),
                                    isCompact = isCompact
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Long-Press Preview & Vertical Action Window (Overlay)
        if (previewEntry != null) {
            val entry = previewEntry!!
            val overlayPadding = if (isCompact) 8.dp else 12.dp
            val previewHeight = minOf(200.dp, (maxHeight - overlayPadding * 2).coerceAtLeast(120.dp))
            val actionColWidth = if (isCompact) 92.dp else 116.dp
            val actionFontSize = if (isCompact) 12.sp else 13.sp
            val actionIconSize = if (isCompact) 15.dp else 17.dp
            val actionContentPadding = PaddingValues(horizontal = if (isCompact) 4.dp else 8.dp, vertical = 0.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colorScheme.containerBackground.copy(alpha = 0.88f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        previewEntry = null
                    }
                    .padding(overlayPadding),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(previewHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}, // Prevent dismiss when tapping dialog itself
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Column: Full clip scrollable card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(surfaceCardBg)
                            .border(BorderStroke(1.dp, surfaceCardBorder), RoundedCornerShape(18.dp))
                            .padding(if (isCompact) 10.dp else 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            if (entry.isImage) {
                                ClipboardImage(
                                    file = imageFile(entry),
                                    maxDim = 900,
                                    crop = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    text = entry.text,
                                    color = surfaceCardFg,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp
                                )
                            }

                            if (entry.isOtp) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "OTP Code",
                                    color = colorScheme.accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Right Column: Three buttons stacked vertically (same color as card, icon and text side by side)
                    Column(
                        modifier = Modifier
                            .width(actionColWidth)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 1. Paste Button (Topmost: rounded top edge radii)
                        Button(
                            onClick = {
                                onClipClick(entry)
                                previewEntry = null
                            },
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = surfaceCardBg,
                                contentColor = surfaceCardFg
                            ),
                            border = BorderStroke(1.dp, surfaceCardBorder),
                            contentPadding = actionContentPadding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = null,
                                    tint = surfaceCardFg,
                                    modifier = Modifier.size(actionIconSize)
                                )
                                Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 6.dp))
                                Text(
                                    text = "Paste",
                                    fontSize = actionFontSize,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = surfaceCardFg
                                )
                            }
                        }

                        // Edit Button (text clips only): the keyboard then types into an edit box above the keys.
                        if (!entry.isImage) {
                            Button(
                                onClick = {
                                    onEditClip(entry)
                                    previewEntry = null
                                },
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = surfaceCardBg,
                                    contentColor = surfaceCardFg
                                ),
                                border = BorderStroke(1.dp, surfaceCardBorder),
                                contentPadding = actionContentPadding,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = null,
                                        tint = surfaceCardFg,
                                        modifier = Modifier.size(actionIconSize)
                                    )
                                    Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 6.dp))
                                    Text(
                                        text = "Edit",
                                        fontSize = actionFontSize,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        color = surfaceCardFg
                                    )
                                }
                            }
                        }

                        // 2. Pin / Unpin Button (Middle: subtle uniform radii)
                        Button(
                            onClick = {
                                onTogglePin(entry)
                                previewEntry = entry.copy(isPinned = !entry.isPinned)
                            },
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = surfaceCardBg,
                                contentColor = surfaceCardFg
                            ),
                            border = BorderStroke(1.dp, surfaceCardBorder),
                            contentPadding = actionContentPadding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (entry.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = if (entry.isPinned) colorScheme.accentColor else surfaceCardFg,
                                    modifier = Modifier.size(actionIconSize)
                                )
                                Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 6.dp))
                                Text(
                                    text = if (entry.isPinned) "Unpin" else "Pin",
                                    fontSize = actionFontSize,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = surfaceCardFg
                                )
                            }
                        }

                        // 3. Delete Button (Bottommost: rounded bottom edge radii)
                        Button(
                            onClick = {
                                onDeleteClip(entry)
                                previewEntry = null
                            },
                            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = surfaceCardBg,
                                contentColor = surfaceCardFg
                            ),
                            border = BorderStroke(1.dp, surfaceCardBorder),
                            contentPadding = actionContentPadding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = null,
                                    tint = surfaceCardFg,
                                    modifier = Modifier.size(actionIconSize)
                                )
                                Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 6.dp))
                                Text(
                                    text = "Delete",
                                    fontSize = actionFontSize,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = surfaceCardFg
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClipboardCard(
    entry: ClipboardEntry,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: () -> Unit,
    imageFile: File? = null,
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colorScheme = KiebordTheme.colorScheme
    val cardBg = colorScheme.effectiveToolbarChipBackground
    val cardFg = colorScheme.effectiveToolbarChipForeground

    if (entry.isImage) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(BorderStroke(1.dp, cardFg.copy(alpha = 0.14f)), RoundedCornerShape(14.dp))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        ) {
            ClipboardImage(file = imageFile, maxDim = 400, crop = true, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000))
                    .clickable { onTogglePin() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (entry.isPinned) "Unpin" else "Pin",
                    tint = if (entry.isPinned) colorScheme.accentColor else Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(BorderStroke(1.dp, cardFg.copy(alpha = 0.14f)), RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = if (isCompact) 8.dp else 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        // Vertically centered clip text with padding on the right for the pin icon
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp, top = if (entry.isOtp) 14.dp else 0.dp)
                .align(Alignment.CenterStart),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = entry.text,
                color = cardFg,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (entry.isOtp) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(CircleShape)
                    .background(colorScheme.accentColor.copy(alpha = 0.18f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "OTP",
                    color = colorScheme.accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(24.dp)
                .clickable { onTogglePin() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (entry.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                contentDescription = if (entry.isPinned) "Unpin" else "Pin",
                tint = if (entry.isPinned) colorScheme.accentColor else cardFg.copy(alpha = 0.48f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
