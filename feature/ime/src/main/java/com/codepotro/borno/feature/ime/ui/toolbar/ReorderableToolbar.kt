package com.codepotro.borno.feature.ime.ui.toolbar

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GifBox
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import com.codepotro.borno.feature.ime.R
import com.codepotro.borno.theme.KiebordTheme
import com.codepotro.borno.theme.effectiveToolbarForeground

enum class ToolbarAction {
    TEXT_EDIT,
    CLIPBOARD,
    THEME_TOGGLE,
    RESIZER,
    FLOATING,
    NUMBER_ROW_TOGGLE,
    SECONDARY_KEYS_TOGGLE,
    KEY_POPUP_TOGGLE,
    EMOJI,
    ONE_HANDED,
    SETTINGS,
    TRADITIONAL_MODE,
    UNDO,
    REDO,
    NUMBER_PAD,
    EMOJI_ROW_TOGGLE,
    TRANSLATE,
    SHARE_BORNO,
    SPLIT_KEYBOARD,
    STICKERS,
    STYLISH_TEXT
}

data class ToolbarItem(
    val action: ToolbarAction,
    val icon: ImageVector? = null,
    val iconResId: Int? = null,
    val description: String
)

@Composable
fun ReorderableToolbar(
    pinnedTools: List<ToolbarAction>,
    onPinnedToolsChange: (List<ToolbarAction>) -> Unit,
    onInterchangeWithDrawer: (toolbarAction: ToolbarAction, drawerAction: ToolbarAction) -> Unit,
    onMoveToDrawer: (toolbarAction: ToolbarAction) -> Unit,
    onActionClick: (ToolbarAction) -> Unit,
    rootCoordinates: LayoutCoordinates?,
    onReportItemBounds: (ToolbarAction, Rect) -> Unit,
    hoveredDrawerAction: ToolbarAction?,
    isOverDrawerBlankSpace: Boolean,
    hoveredByDrawerAction: ToolbarAction?,
    modifier: Modifier = Modifier,
    isDrawerDropTarget: Boolean = false,
    isActionActive: ((ToolbarAction) -> Boolean)? = null,
    isEmojiActive: Boolean = false,
    isResizerActive: Boolean = false,
    isFloatingActive: Boolean = false,
    isNumberRowActive: Boolean = false,
    isSecondaryKeysActive: Boolean = false,
    isOneHandedActive: Boolean = false,
    isTextEditActive: Boolean = false,
    isClipboardActive: Boolean = false,
    isTraditionalModeActive: Boolean = false,
    isNumberPadActive: Boolean = false,
    isEmojiRowActive: Boolean = false,
    isSplitActive: Boolean = false,
    isTranslatorActive: Boolean = false,
    isStickersActive: Boolean = false,
    isStylishActive: Boolean = false,
    isCustomizeMode: Boolean = false,
    scaleFactor: Float = 1.0f,
    isToolEnabled: (ToolbarAction) -> Boolean = { true },
    onDraggingStateChange: (draggingAction: ToolbarAction?, fingerPosInRoot: Offset?) -> Unit = { _, _ -> }
) {
    val colorScheme = KiebordTheme.colorScheme
    val density = LocalDensity.current

    val currentPinnedTools by rememberUpdatedState(pinnedTools)
    val currentOnPinnedChange by rememberUpdatedState(onPinnedToolsChange)
    val currentOnInterchange by rememberUpdatedState(onInterchangeWithDrawer)
    val currentOnMoveToDrawer by rememberUpdatedState(onMoveToDrawer)
    val currentOnDraggingStateChange by rememberUpdatedState(onDraggingStateChange)
    val currentHoveredDrawerAction by rememberUpdatedState(hoveredDrawerAction)
    val currentIsOverBlankSpace by rememberUpdatedState(isOverDrawerBlankSpace)
    val currentIsCustomizeMode by rememberUpdatedState(isCustomizeMode)

    if (pinnedTools.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            if (isCustomizeMode) {
                Text(
                    text = "Drag tools here",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.keyForeground.copy(alpha = 0.45f)
                )
            }
        }
        return
    }

    val allActionMap = remember {
        mapOf(
            ToolbarAction.TEXT_EDIT to ToolbarItem(ToolbarAction.TEXT_EDIT, iconResId = R.drawable.ic_text_edit, description = "Text Edit"),
            ToolbarAction.CLIPBOARD to ToolbarItem(ToolbarAction.CLIPBOARD, icon = Icons.AutoMirrored.Outlined.Assignment, description = "Clipboard"),
            ToolbarAction.THEME_TOGGLE to ToolbarItem(ToolbarAction.THEME_TOGGLE, icon = Icons.Outlined.Palette, description = "Themes"),
            ToolbarAction.RESIZER to ToolbarItem(ToolbarAction.RESIZER, iconResId = R.drawable.ic_resize, description = "Resize Keyboard"),
            ToolbarAction.FLOATING to ToolbarItem(ToolbarAction.FLOATING, iconResId = R.drawable.ic_floating_keyboard, description = "Floating Keyboard"),
            ToolbarAction.NUMBER_ROW_TOGGLE to ToolbarItem(ToolbarAction.NUMBER_ROW_TOGGLE, icon = Icons.Filled.Pin, description = "Number Row"),
            ToolbarAction.SECONDARY_KEYS_TOGGLE to ToolbarItem(ToolbarAction.SECONDARY_KEYS_TOGGLE, iconResId = R.drawable.ic_key_hints, description = "Key Hints"),
            ToolbarAction.KEY_POPUP_TOGGLE to ToolbarItem(ToolbarAction.KEY_POPUP_TOGGLE, iconResId = R.drawable.ic_key_popup, description = "Key Popup"),
            ToolbarAction.EMOJI to ToolbarItem(ToolbarAction.EMOJI, icon = Icons.Outlined.Mood, description = "Emojis"),
            ToolbarAction.ONE_HANDED to ToolbarItem(ToolbarAction.ONE_HANDED, iconResId = R.drawable.ic_one_handed, description = "One-Handed"),
            ToolbarAction.SETTINGS to ToolbarItem(ToolbarAction.SETTINGS, icon = Icons.Filled.Settings, description = "Settings"),
            ToolbarAction.TRADITIONAL_MODE to ToolbarItem(ToolbarAction.TRADITIONAL_MODE, iconResId = R.drawable.ic_traditional, description = "Traditional Mode"),
            ToolbarAction.UNDO to ToolbarItem(ToolbarAction.UNDO, iconResId = R.drawable.ic_undo, description = "Undo"),
            ToolbarAction.REDO to ToolbarItem(ToolbarAction.REDO, iconResId = R.drawable.ic_redo, description = "Redo"),
            ToolbarAction.NUMBER_PAD to ToolbarItem(ToolbarAction.NUMBER_PAD, icon = Icons.Outlined.Dialpad, description = "Number Pad"),
            ToolbarAction.EMOJI_ROW_TOGGLE to ToolbarItem(ToolbarAction.EMOJI_ROW_TOGGLE, icon = Icons.Outlined.Mood, description = "Emoji Row"),
            ToolbarAction.TRANSLATE to ToolbarItem(ToolbarAction.TRANSLATE, icon = Icons.Outlined.Translate, description = "Translate"),
            ToolbarAction.SPLIT_KEYBOARD to ToolbarItem(ToolbarAction.SPLIT_KEYBOARD, icon = Icons.Outlined.VerticalSplit, description = "Split Keyboard"),
            ToolbarAction.STICKERS to ToolbarItem(ToolbarAction.STICKERS, icon = Icons.Outlined.GifBox, description = "GIF & Stickers"),
            ToolbarAction.STYLISH_TEXT to ToolbarItem(ToolbarAction.STYLISH_TEXT, icon = Icons.Outlined.TextFields, description = "Stylish Text"),
            ToolbarAction.SHARE_BORNO to ToolbarItem(ToolbarAction.SHARE_BORNO, icon = Icons.Outlined.Share, description = "Share Borno")
        )
    }

    var draggingAction by remember { mutableStateOf<ToolbarAction?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(0) }
    var accumulatedDragX by remember { mutableFloatStateOf(0f) }
    var accumulatedDragY by remember { mutableFloatStateOf(0f) }
    var itemStartOffsetInRoot by remember { mutableStateOf(Offset.Zero) }
    var toolbarWidthPx by remember { mutableFloatStateOf(0f) }

    val removeThresholdPx = with(density) { 36.dp.toPx() }
    val isOverRemoveThreshold = currentIsCustomizeMode && draggingAction != null && accumulatedDragY > removeThresholdPx
    val isDraggingInsideToolbar = draggingAction != null && !isOverRemoveThreshold

    val slotWidthPx = if (pinnedTools.isNotEmpty() && toolbarWidthPx > 0f) {
        toolbarWidthPx / pinnedTools.size
    } else {
        with(density) { 58.dp.toPx() }
    }

    val hoveredSlot = if (draggingAction != null && slotWidthPx > 0f && pinnedTools.isNotEmpty()) {
        val fingerCenterX = (dragStartIndex + 0.5f) * slotWidthPx + accumulatedDragX
        (fingerCenterX / slotWidthPx).toInt().coerceIn(0, pinnedTools.lastIndex)
    } else {
        dragStartIndex
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            // Shows that letting go now puts the dragged icon here.
            .background(
                if (isDrawerDropTarget) colorScheme.accentColor.copy(alpha = 0.18f) else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .onGloballyPositioned { coords ->
                toolbarWidthPx = coords.size.width.toFloat()
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        pinnedTools.forEachIndexed { index, action ->
            val item = allActionMap[action]
            if (item != null) {
                key(action) {
                    val isActive = isActionActive?.invoke(action) ?: when (action) {
                        ToolbarAction.EMOJI -> isEmojiActive
                        ToolbarAction.RESIZER -> isResizerActive
                        ToolbarAction.FLOATING -> isFloatingActive
                        ToolbarAction.NUMBER_ROW_TOGGLE -> isNumberRowActive
                        ToolbarAction.SECONDARY_KEYS_TOGGLE -> isSecondaryKeysActive
                        ToolbarAction.ONE_HANDED -> isOneHandedActive
                        ToolbarAction.TEXT_EDIT -> isTextEditActive
                        ToolbarAction.CLIPBOARD -> isClipboardActive
                        ToolbarAction.TRADITIONAL_MODE -> isTraditionalModeActive
                        ToolbarAction.NUMBER_PAD -> isNumberPadActive
                        ToolbarAction.EMOJI_ROW_TOGGLE -> isEmojiRowActive
                        ToolbarAction.SPLIT_KEYBOARD -> isSplitActive
                        ToolbarAction.STICKERS -> isStickersActive
                        ToolbarAction.STYLISH_TEXT -> isStylishActive
                        ToolbarAction.TRANSLATE -> isTranslatorActive
                        else -> false
                    }
                    val isDraggingThisItem = draggingAction == action
                val isHoveredByDrawerItem = hoveredByDrawerAction == action

                // Smooth animated transition for non-dragged items to slide aside!
                val targetShiftX = when {
                    !isDraggingInsideToolbar -> 0f
                    isDraggingThisItem -> 0f
                    hoveredSlot > dragStartIndex && index in (dragStartIndex + 1)..hoveredSlot -> -slotWidthPx
                    hoveredSlot < dragStartIndex && index in hoveredSlot until dragStartIndex -> slotWidthPx
                    else -> 0f
                }

                val animatedShiftX by animateFloatAsState(
                    targetValue = targetShiftX,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "shiftX_$action"
                )

                // Dragged item tracks finger continuously; other items slide smoothly
                val visualTranslationX = if (isDraggingThisItem) accumulatedDragX else animatedShiftX
                val visualTranslationY = if (isDraggingThisItem) accumulatedDragY else 0f

                val isDropTargetSlot = isDraggingInsideToolbar && index == hoveredSlot

                var itemCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    val isEnabled = isToolEnabled(action)
                    val slotWidthDp = with(density) { slotWidthPx.toDp() }
                    val maxSlotWidth = (slotWidthDp - (4 * scaleFactor).dp).coerceAtLeast((20 * scaleFactor).coerceIn(16f, 28f).dp)
                    val desiredWidth = (if (isCustomizeMode) 56.dp else 48.dp) * scaleFactor
                    val tileWidth = minOf(maxSlotWidth, desiredWidth).coerceAtLeast(18.dp)
                    val tileHeight = (34 * scaleFactor).coerceIn(24f, 40f).dp
                    val tileShape = RoundedCornerShape((8 * scaleFactor).coerceIn(4f, 10f).dp)

                    // The Tool Tile
                    Box(
                        modifier = Modifier
                            .size(tileWidth, tileHeight)
                            .zIndex(if (isDraggingThisItem) 100f else 1f)
                            .onGloballyPositioned { coords ->
                                itemCoordinates = coords
                                rootCoordinates?.let { root ->
                                    if (coords.isAttached && root.isAttached) {
                                        onReportItemBounds(action, root.localBoundingBoxOf(coords))
                                    }
                                }
                            }
                            .graphicsLayer {
                                translationX = visualTranslationX
                                translationY = visualTranslationY
                                scaleX = if (isDraggingThisItem || isHoveredByDrawerItem) 1.08f else 1f
                                scaleY = if (isDraggingThisItem || isHoveredByDrawerItem) 1.08f else 1f
                            }
                            .clip(tileShape)
                            .background(
                                when {
                                    !isEnabled -> if (isCustomizeMode) colorScheme.keyBackground.copy(alpha = 0.35f) else Color.Transparent
                                    isHoveredByDrawerItem -> colorScheme.accentColor.copy(alpha = 0.35f)
                                    isDraggingThisItem -> colorScheme.keyBackground
                                    isActive -> colorScheme.effectiveActiveOptionHighlight.copy(alpha = 0.22f)
                                    isCustomizeMode -> colorScheme.keyBackground
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                width = if (isDraggingThisItem || isHoveredByDrawerItem || isActive || isCustomizeMode) (1.5f * scaleFactor).coerceAtLeast(1f).dp else 0.dp,
                                color = when {
                                    !isEnabled -> if (isCustomizeMode) colorScheme.keyForeground.copy(alpha = 0.08f) else Color.Transparent
                                    isHoveredByDrawerItem || isDraggingThisItem -> colorScheme.accentColor
                                    isActive -> colorScheme.effectiveActiveOptionHighlight
                                    isCustomizeMode -> colorScheme.keyForeground.copy(alpha = 0.22f)
                                    else -> Color.Transparent
                                },
                                shape = tileShape
                            )
                            .pointerInput(action) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { localOffset ->
                                        draggingAction = action
                                        dragStartIndex = currentPinnedTools.indexOf(action)
                                        accumulatedDragX = 0f
                                        accumulatedDragY = 0f
                                        itemCoordinates?.let { coords ->
                                            rootCoordinates?.let { root ->
                                                if (coords.isAttached && root.isAttached) {
                                                    val myBox = root.localBoundingBoxOf(coords)
                                                    itemStartOffsetInRoot = myBox.topLeft + localOffset
                                                    currentOnDraggingStateChange(action, itemStartOffsetInRoot)
                                                }
                                            }
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        accumulatedDragX += dragAmount.x
                                        accumulatedDragY += dragAmount.y
                                        val currentFinger = itemStartOffsetInRoot + Offset(accumulatedDragX, accumulatedDragY)
                                        currentOnDraggingStateChange(action, currentFinger)
                                    },
                                    onDragEnd = {
                                        val draggedAct = draggingAction
                                        if (draggedAct != null) {
                                            val currentPinned = currentPinnedTools
                                            val fromIndex = currentPinned.indexOf(draggedAct)
                                            val targetSlot = if (slotWidthPx > 0f && currentPinned.isNotEmpty()) {
                                                val fingerCenterX = (fromIndex.coerceAtLeast(0) + 0.5f) * slotWidthPx + accumulatedDragX
                                                (fingerCenterX / slotWidthPx).toInt().coerceIn(0, currentPinned.lastIndex)
                                            } else fromIndex

                                            if (currentIsCustomizeMode && currentHoveredDrawerAction != null && currentHoveredDrawerAction != draggedAct) {
                                                // Dragged directly over a specific drawer item -> SWAP!
                                                currentOnInterchange(draggedAct, currentHoveredDrawerAction!!)
                                            } else if (currentIsCustomizeMode && (currentIsOverBlankSpace || accumulatedDragY > removeThresholdPx)) {
                                                // Dragged down to drawer gap or blank space -> PLACE IN DRAWER!
                                                currentOnMoveToDrawer(draggedAct)
                                            } else {
                                                if (fromIndex != -1 && targetSlot in 0..currentPinned.lastIndex && fromIndex != targetSlot) {
                                                    // Reorder within toolbar with safe distinct list
                                                    val mutable = currentPinned.toMutableList()
                                                    val moved = mutable.removeAt(fromIndex)
                                                    mutable.add(targetSlot, moved)
                                                    currentOnPinnedChange(mutable.distinct())
                                                }
                                            }
                                        }
                                        draggingAction = null
                                        accumulatedDragX = 0f
                                        accumulatedDragY = 0f
                                        currentOnDraggingStateChange(null, null)
                                    },
                                    onDragCancel = {
                                        draggingAction = null
                                        accumulatedDragX = 0f
                                        accumulatedDragY = 0f
                                        currentOnDraggingStateChange(null, null)
                                    }
                                )
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = isEnabled && draggingAction == null
                            ) {
                                onActionClick(item.action)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val isCustomIcon = item.iconResId != null
                        val maxIconInTile = (tileWidth - 2.dp).value.coerceAtLeast(14f)
                        val iconSizeDp = if (isCustomIcon) {
                            (26f * scaleFactor).coerceIn(16f, maxIconInTile)
                        } else {
                            (23f * scaleFactor).coerceIn(14f, maxIconInTile)
                        }
                        val iconModifier = Modifier.size(iconSizeDp.dp)
                        val iconTint = when {
                            !isEnabled -> colorScheme.effectiveToolbarForeground.copy(alpha = 0.32f)
                            isDraggingThisItem || isHoveredByDrawerItem -> colorScheme.accentColor
                            isActive -> colorScheme.effectiveActiveOptionHighlight
                            isCustomizeMode -> colorScheme.keyForeground
                            else -> colorScheme.effectiveToolbarForeground
                        }
                        if (isHoveredByDrawerItem) {
                            Icon(
                                imageVector = Icons.Outlined.SwapHoriz,
                                contentDescription = item.description,
                                tint = iconTint,
                                modifier = iconModifier
                            )
                        } else if (item.iconResId != null) {
                            Icon(
                                painter = painterResource(item.iconResId),
                                contentDescription = item.description,
                                tint = iconTint,
                                modifier = iconModifier
                            )
                        } else if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.description,
                                tint = iconTint,
                                modifier = iconModifier
                            )
                        }
                    }
                }
            }
        }
    }
}
}
