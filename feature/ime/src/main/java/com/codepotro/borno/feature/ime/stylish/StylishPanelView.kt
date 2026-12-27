package com.codepotro.borno.feature.ime.stylish

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.theme.KiebordTheme

/** Style list with live previews. [selected] is null while typing normally. */
@Composable
fun StylishPanelView(
    selected: StylishStyle?,
    onSelect: (StylishStyle?) -> Unit,
    onClose: () -> Unit,
    height: Dp,
    modifier: Modifier = Modifier
) {
    val colors = KiebordTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(colors.containerBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Stylish Text", color = colors.keyForeground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                "Back to keyboard",
                color = colors.accentColor,
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onClose).padding(8.dp)
            )
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp)) {
            item { StyleRow("Normal typing", "Hello", selected == null) { onSelect(null) } }
            items(StylishStyle.values().toList()) { style ->
                StyleRow(style.label, style.apply("Hello World"), selected == style) { onSelect(style) }
            }
        }
    }
}

@Composable
private fun StyleRow(name: String, preview: String, active: Boolean, onClick: () -> Unit) {
    val colors = KiebordTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (active) colors.accentColor.copy(alpha = 0.22f) else colors.keyForeground.copy(alpha = 0.06f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, color = colors.keyForeground, fontSize = 13.sp)
        Text(preview, color = colors.keyForeground, fontSize = 17.sp)
    }
}
