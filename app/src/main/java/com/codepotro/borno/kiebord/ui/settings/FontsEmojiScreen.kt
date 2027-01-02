package com.codepotro.borno.kiebord.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.data.prefs.KiebordPreferences
import kotlin.math.roundToInt

/** Emoji settings first, then the font and size of the suggestion words. */
@Composable
fun FontsEmojiScreen(
    preferences: KiebordPreferences,
    onUpdateEmojiSizeStep: (Int) -> Unit,
    onUpdateEmojiInSymbols: (Boolean) -> Unit,
    onUpdateSuggestionFont: (String) -> Unit,
    onUpdateSuggestionSizeStep: (Int) -> Unit,
    onUpdateFontOnKeys: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp)
    ) {
        SettingsCategoryHeader(title = "Emoji")

        SettingsGroup(modifier = Modifier.padding(horizontal = 16.dp)) {
            SettingsToggleItem(
                title = "Emoji in symbols keyboard",
                subtitle = "Show the last used emoji in the toolbar while ?123 is open",
                checked = preferences.emojiInSymbols,
                position = GroupPosition.TOP,
                onCheckedChange = onUpdateEmojiInSymbols
            )
            SettingsSliderItem(
                title = "Emoji size",
                subtitle = "Set the size of emoji. Bigger emoji means fewer in a row.",
                value = preferences.emojiSizeStep.toFloat(),
                valueRange = 0f..(KiebordPreferences.EMOJI_SIZE_SCALES.size - 1).toFloat(),
                steps = KiebordPreferences.EMOJI_SIZE_SCALES.size - 2,
                valueLabel = "",
                trailing = {
                    // Same as the suggestion size card: only offered once the size has been changed.
                    if (preferences.emojiSizeStep != KiebordPreferences.DEFAULT_EMOJI_SIZE_STEP) {
                        FilledTonalButton(
                            onClick = { onUpdateEmojiSizeStep(KiebordPreferences.DEFAULT_EMOJI_SIZE_STEP) },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Default", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                },
                position = GroupPosition.BOTTOM,
                onValueChange = { onUpdateEmojiSizeStep(it.roundToInt()) }
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("😂", "😘", "😀", "❤️", "😭", "😎", "🔥", "🎉").take((8 / preferences.emojiSizeScale).roundToInt().coerceIn(4, 8)).forEach {
                Text(text = it, fontSize = (22f * preferences.emojiSizeScale).sp)
            }
        }
        SuggestionAppearanceSection(preferences, onUpdateSuggestionFont, onUpdateSuggestionSizeStep, onUpdateFontOnKeys)
    }
}
