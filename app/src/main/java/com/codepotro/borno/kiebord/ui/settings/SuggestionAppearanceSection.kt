package com.codepotro.borno.kiebord.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Path
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.Canvas
import com.codepotro.borno.theme.KeyboardFontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.data.prefs.KiebordPreferences
import com.codepotro.borno.feature.ime.ui.suggestion.SuggestionFonts
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Font and size of the words in the suggestion bar (the font optionally on the keys too). */
@Composable
fun SuggestionAppearanceSection(
    preferences: KiebordPreferences,
    onUpdateFont: (String) -> Unit,
    onUpdateSizeStep: (Int) -> Unit,
    onUpdateFontOnKeys: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalSettingsColors.current
    val scope = rememberCoroutineScope()
    var custom by remember { mutableStateOf(SuggestionFonts.customFonts(context)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = withContext(Dispatchers.IO) { SuggestionFonts.import(context, uri) }
            if (name == null) {
                Toast.makeText(context, "Could not add this file. Choose a .ttf or .otf font.", Toast.LENGTH_LONG).show()
            } else {
                custom = SuggestionFonts.customFonts(context)
                onUpdateFont(SuggestionFonts.customChoice(name))
            }
        }
    }

    val choices = listOf(
        SuggestionFonts.DEFAULT to "Default",
        SuggestionFonts.SYSTEM to "System",
        SuggestionFonts.HADI to "Hadi",
        SuggestionFonts.BORNOMALA to "Bornomala"
    ) + custom.map { SuggestionFonts.customChoice(it) to it.substringBeforeLast('.') }

    // A font that is no longer offered or was removed behaves like Default, so show it that way.
    val current = preferences.suggestionFont.takeIf { saved -> choices.any { it.first == saved } }
        ?: SuggestionFonts.DEFAULT

    SettingsCategoryHeader(title = "Font & Suggestion Size")

    SettingsGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
        SettingsItemCard(position = GroupPosition.TOP) {
            FontDropdown(choices, current, onUpdateFont)
        }
        SettingsToggleItem(
            title = "Use this font on the keys too",
            subtitle = "Off: only the suggestion bar changes. Default keeps the usual key font.",
            checked = preferences.fontOnKeys,
            position = GroupPosition.MIDDLE,
            onCheckedChange = onUpdateFontOnKeys
        )
        SettingsSliderItem(
            title = "Suggestion text size",
            subtitle = "Bigger text means fewer words in view.",
            value = preferences.suggestionSizeStep.toFloat(),
            valueRange = 0f..(KiebordPreferences.SUGGESTION_SIZE_SCALES.size - 1).toFloat(),
            steps = KiebordPreferences.SUGGESTION_SIZE_SCALES.size - 2,
            valueLabel = "",
            trailing = {
                // Only offered once the size has been changed.
                if (preferences.suggestionSizeStep != KiebordPreferences.DEFAULT_SUGGESTION_SIZE_STEP) {
                    FilledTonalButton(
                        onClick = { onUpdateSizeStep(KiebordPreferences.DEFAULT_SUGGESTION_SIZE_STEP) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Default", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            },
            position = GroupPosition.BOTTOM,
            onValueChange = { onUpdateSizeStep(it.roundToInt()) }
        )
    }

    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalButton(
            onClick = { picker.launch(arrayOf("*/*")) },
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Upload font", fontSize = 13.sp)
        }
        val selected = custom.firstOrNull { SuggestionFonts.customChoice(it) == preferences.suggestionFont }
        if (selected != null) {
            TextButton(onClick = {
                SuggestionFonts.delete(context, selected)
                custom = SuggestionFonts.customFonts(context)
                onUpdateFont(SuggestionFonts.DEFAULT)
            }) { Text("Remove this font") }
        }
    }
}

private const val FONT_SAMPLE_BANGLA = "চিহ্ন অপরাহ্ণ ক্ষমা স্বাধীন বিজ্ঞান কর্মী "
private const val FONT_SAMPLE_ENGLISH = "Hello World"

/** The chosen font; tapping it lists every font, each with a sample written in it. */
@Composable
private fun FontDropdown(
    choices: List<Pair<String, String>>,
    current: String,
    onSelect: (String) -> Unit
) {
    val colors = LocalSettingsColors.current
    var open by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val menuWidth = maxWidth
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Font", color = colors.sectionTitle, fontSize = 13.sp)
                Text(text = fontSample(choices.first { it.first == current }), fontSize = 14.sp)
            }
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose font")
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.width(menuWidth)
        ) {
            choices.forEach { item ->
                DropdownMenuItem(
                    text = { Text(text = fontSample(item), fontSize = 14.sp, lineHeight = 21.sp) },
                    contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                    trailingIcon = if (item.first == current) {
                        { SelectedTick() }
                    } else {
                        null
                    },
                    onClick = {
                        open = false
                        onSelect(item.first)
                    }
                )
            }
        }
    }
}

/** A heavy, tapered tick like the check-mark bullet in word processors. */
@Composable
private fun SelectedTick() {
    val color = LocalContentColor.current
    Canvas(modifier = Modifier.size(20.dp).semantics { contentDescription = "Selected" }) {
        val w = size.width
        val h = size.height
        val tick = Path().apply {
            moveTo(w * 0.02f, h * 0.58f)
            quadraticTo(w * 0.16f, h * 0.40f, w * 0.30f, h * 0.50f)
            lineTo(w * 0.40f, h * 0.64f)
            quadraticTo(w * 0.62f, h * 0.24f, w * 0.96f, h * 0.06f)
            lineTo(w, h * 0.14f)
            quadraticTo(w * 0.70f, h * 0.46f, w * 0.46f, h * 0.96f)
            lineTo(w * 0.32f, h * 0.96f)
            quadraticTo(w * 0.20f, h * 0.72f, w * 0.02f, h * 0.58f)
            close()
        }
        drawPath(tick, color)
    }
}

/** "Hadi - sample": the name in the usual font, the sample in the font itself. */
@Composable
private fun fontSample(choice: Pair<String, String>): AnnotatedString {
    val context = LocalContext.current
    val family = remember(choice.first) { SuggestionFonts.family(context, choice.first) }
    return buildAnnotatedString {
        append("${choice.second} - ")
        // Default: the phone's font for Bangla and the keyboard font for English, as in the bar.
        withStyle(SpanStyle(fontFamily = family ?: FontFamily.Default)) { append(FONT_SAMPLE_BANGLA) }
        withStyle(SpanStyle(fontFamily = family ?: KeyboardFontFamily)) { append(FONT_SAMPLE_ENGLISH) }
    }
}
