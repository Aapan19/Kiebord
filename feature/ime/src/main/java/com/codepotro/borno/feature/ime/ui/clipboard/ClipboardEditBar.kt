package com.codepotro.borno.feature.ime.ui.clipboard

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.theme.KiebordTheme

/**
 * Shown above the keys while a clipboard entry is being edited. The keyboard types into the box here
 * (not into the app's field). Tap the text to move the caret, then Save or Cancel.
 */
@Composable
fun ClipboardEditBar(
    text: () -> String,
    cursor: () -> Int,
    onCursorMove: (Int) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = KiebordTheme.colorScheme
    val fg = colors.keyForeground

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.containerBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Edit clip", color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "Cancel", color = fg.copy(alpha = 0.85f), fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onCancel() }.padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Text(
                "Save", color = colors.accentColor, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onSave() }.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        val typed = text()
        val caret = cursor().coerceIn(0, typed.length)
        val boxScroll = rememberScrollState()
        var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
        val blink = androidx.compose.animation.core.rememberInfiniteTransition(label = "clipCaret")
        val caretAlpha by blink.animateFloat(
            initialValue = 1f, targetValue = 0f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.keyframes { durationMillis = 1000; 1f at 0; 1f at 500; 0f at 501; 0f at 1000 }
            ),
            label = "clipCaretAlpha"
        )
        LaunchedEffect(caret, typed, layout) {
            val l = layout ?: return@LaunchedEffect
            if (typed.isEmpty()) return@LaunchedEffect
            val rect = l.getCursorRect(caret.coerceIn(0, l.layoutInput.text.length))
            val viewport = boxScroll.viewportSize
            if (rect.bottom > boxScroll.value + viewport) boxScroll.animateScrollTo(rect.bottom.toInt() - viewport)
            else if (rect.top < boxScroll.value) boxScroll.animateScrollTo(rect.top.toInt())
        }
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(fg.copy(alpha = 0.08f))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (typed.isEmpty()) {
                Box(Modifier.width(2.dp).height(20.dp).background(fg.copy(alpha = caretAlpha)))
            } else {
                Box(Modifier.heightIn(max = 110.dp).verticalScroll(boxScroll)) {
                    androidx.compose.foundation.text.BasicText(
                        typed,
                        style = androidx.compose.ui.text.TextStyle(color = fg, fontSize = 16.sp),
                        onTextLayout = { layout = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(typed) {
                                detectTapGestures { pos -> layout?.let { onCursorMove(it.getOffsetForPosition(pos)) } }
                            }
                            .drawWithContent {
                                drawContent()
                                layout?.let { l ->
                                    val r = l.getCursorRect(caret.coerceIn(0, typed.length))
                                    drawRect(
                                        fg.copy(alpha = caretAlpha),
                                        topLeft = androidx.compose.ui.geometry.Offset(r.left, r.top),
                                        size = androidx.compose.ui.geometry.Size(2.dp.toPx(), r.height)
                                    )
                                }
                            }
                    )
                }
            }
        }
    }
}
