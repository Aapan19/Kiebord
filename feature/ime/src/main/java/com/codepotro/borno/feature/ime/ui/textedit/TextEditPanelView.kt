package com.codepotro.borno.feature.ime.ui.textedit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.codepotro.borno.theme.KiebordTheme
import com.codepotro.borno.theme.ThemeColorUtils

@Composable
fun TextEditPanelView(
    onTextAction: (TextAction, isSelecting: Boolean) -> Boolean,
    onClose: () -> Unit,
    height: Dp,
    hasTextSelection: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colorScheme = KiebordTheme.colorScheme
    val accentColor = colorScheme.accentColor
    var isSelecting by remember { mutableStateOf(false) }
    var isAllSelected by remember { mutableStateOf(false) }

    LaunchedEffect(hasTextSelection) {
        if (!hasTextSelection) {
            isAllSelected = false
        }
    }

    val buttonShape = RoundedCornerShape(12.dp)
    val navKeyBg = colorScheme.keyBackground
    val actionKeyBg = colorScheme.actionKeyBackground

    val navKeyFg = ThemeColorUtils.ensureContrast(
        foreground = colorScheme.keyForeground,
        background = navKeyBg,
        minContrast = 4.0f
    )
    val actionKeyFg = ThemeColorUtils.ensureContrast(
        foreground = colorScheme.actionKeyForeground,
        background = actionKeyBg,
        minContrast = 4.0f
    )
    val activeSelectFg = ThemeColorUtils.ensureContrast(
        foreground = if (colorScheme.accentForeground != Color.Unspecified) colorScheme.accentForeground else colorScheme.actionKeyForeground,
        background = accentColor,
        minContrast = 4.0f
    )
    val headerFg = ThemeColorUtils.ensureContrast(
        foreground = colorScheme.keyForeground,
        background = colorScheme.containerBackground,
        minContrast = 3.5f
    )

    val hasBackdrop = colorScheme.themeSpec?.background?.image != null || colorScheme.themeSpec?.background?.gradient != null
    val panelBg = if (hasBackdrop) Color.Transparent else colorScheme.containerBackground

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(panelBg)
    ) {
        val isCompact = maxWidth < 310.dp
        val isVeryCompact = maxWidth < 260.dp
        val horizontalPadding = if (isCompact) 6.dp else 8.dp
        val itemGap = if (isCompact) 4.dp else 6.dp
        val headerTitleSize = if (isCompact) 16.sp else 18.sp
        val selectFontSize = if (isVeryCompact) 12.sp else if (isCompact) 13.sp else 14.sp
        val actionFontSize = if (isVeryCompact) 11.sp else if (isCompact) 12.sp else 13.sp
        val sideChevronWeight = if (isCompact) 0.92f else 1.0f
        val centerColWeight = 1.1f
        val rightActionWeight = if (isCompact) 1.26f else 1.1f
        val lowerSideWeight = sideChevronWeight + (centerColWeight / 2f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding)
                .padding(bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(itemGap)
        ) {
            // 1. Header with back arrow circle and "Text editing" title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 32.dp else 34.dp)
                        .clip(CircleShape)
                        .background(Color(0x22FFFFFF))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = headerFg,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = "Text editing",
                    color = headerFg,
                    fontWeight = FontWeight.Normal,
                    fontSize = headerTitleSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 2. Upper Control Deck: 3 rows tall (Rows 1, 2, 3)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(3f),
                horizontalArrangement = Arrangement.spacedBy(itemGap)
            ) {
                // Column 1: Tall Left Chevron (<) spanning full 3-row height
                Box(
                    modifier = Modifier
                        .weight(sideChevronWeight)
                        .fillMaxHeight()
                        .clip(buttonShape)
                        .background(navKeyBg)
                        .clickable {
                            isAllSelected = false
                            onTextAction(TextAction.MOVE_LEFT, isSelecting)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Left",
                        tint = navKeyFg,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Column 2: Center 3 buttons (Up ^, Select, Down v)
                Column(
                    modifier = Modifier
                        .weight(centerColWeight)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(itemGap)
                ) {
                    // Up (^)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(buttonShape)
                            .background(navKeyBg)
                            .clickable {
                                isAllSelected = false
                                onTextAction(TextAction.MOVE_UP, isSelecting)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowUp,
                            contentDescription = "Up",
                            tint = navKeyFg,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Select
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(buttonShape)
                            .background(if (isSelecting) accentColor else navKeyBg)
                            .clickable {
                                isSelecting = !isSelecting
                                if (!isSelecting) isAllSelected = false
                                onTextAction(TextAction.SELECT, isSelecting)
                            }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Select",
                            color = if (isSelecting) activeSelectFg else navKeyFg,
                            fontSize = selectFontSize,
                            fontWeight = if (isSelecting) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Down (v)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(buttonShape)
                            .background(navKeyBg)
                            .clickable {
                                isAllSelected = false
                                onTextAction(TextAction.MOVE_DOWN, isSelecting)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Down",
                            tint = navKeyFg,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Column 3: Tall Right Chevron (>) spanning full 3-row height
                Box(
                    modifier = Modifier
                        .weight(sideChevronWeight)
                        .fillMaxHeight()
                        .clip(buttonShape)
                        .background(navKeyBg)
                        .clickable {
                            isAllSelected = false
                            onTextAction(TextAction.MOVE_RIGHT, isSelecting)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Right",
                        tint = navKeyFg,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Column 4: Right Actions (Select all, Copy, Paste)
                Column(
                    modifier = Modifier
                        .weight(rightActionWeight)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(itemGap)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(buttonShape)
                            .background(actionKeyBg)
                            .clickable {
                                if (isAllSelected) {
                                    isAllSelected = false
                                    isSelecting = false
                                    onTextAction(TextAction.CUT, false)
                                } else if (onTextAction(TextAction.SELECT_ALL, true)) {
                                    isSelecting = true
                                    isAllSelected = true
                                }
                            }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isAllSelected) "Cut" else "Select all",
                            color = actionKeyFg,
                            fontSize = actionFontSize,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Copy (dimmed if not selecting, active when selecting)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(buttonShape)
                            .background(actionKeyBg)
                            .clickable { onTextAction(TextAction.COPY, isSelecting) }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Copy",
                            color = actionKeyFg,
                            fontSize = actionFontSize,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Paste
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(buttonShape)
                            .background(actionKeyBg)
                            .clickable {
                                isAllSelected = false
                                isSelecting = false
                                onTextAction(TextAction.PASTE, false)
                            }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Paste",
                            color = actionKeyFg,
                            fontSize = actionFontSize,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // 3. Lower Control Row (Row 4): [ |< ]  [ >| ]  [ ⌫ ]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(itemGap)
            ) {
                // Jump to Start (|<) spanning width of Col 1 + half of Col 2
                Box(
                    modifier = Modifier
                        .weight(lowerSideWeight)
                        .fillMaxHeight()
                        .clip(buttonShape)
                        .background(navKeyBg)
                        .clickable {
                            isAllSelected = false
                            onTextAction(TextAction.LINE_START, isSelecting)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "|<",
                        color = navKeyFg,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Jump to End (>|) spanning width of half of Col 2 + Col 3
                Box(
                    modifier = Modifier
                        .weight(lowerSideWeight)
                        .fillMaxHeight()
                        .clip(buttonShape)
                        .background(navKeyBg)
                        .clickable {
                            isAllSelected = false
                            onTextAction(TextAction.LINE_END, isSelecting)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = ">|",
                        color = navKeyFg,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Backspace key spanning width of Col 4
                Box(
                    modifier = Modifier
                        .weight(rightActionWeight)
                        .fillMaxHeight()
                        .clip(buttonShape)
                        .background(actionKeyBg)
                        .clickable {
                            isAllSelected = false
                            isSelecting = false
                            onTextAction(TextAction.DELETE_BACKWARD, false)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Backspace,
                        contentDescription = "Backspace",
                        tint = actionKeyFg,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
