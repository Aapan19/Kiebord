package com.codepotro.borno.kiebord.ui.settings

import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import com.codepotro.borno.feature.ime.voice.OfflineVoiceModel
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.codepotro.borno.data.prefs.KiebordPreferences

@Composable
fun VoiceTypingScreen(
    preferences: KiebordPreferences,
    onUpdateVoiceTypingEnabled: (Boolean) -> Unit,
    onUpdateVoiceTypingProvider: (String) -> Unit,
    onUpdateVoiceSpokenPunctuation: (Boolean) -> Unit = {},
    onUpdateVoiceOfflineLanguage: (String) -> Unit = {},
    onUpdateVoiceAutoPunctuation: (Boolean) -> Unit = {}
) {
    val scrollState = rememberScrollState()
    val colors = LocalSettingsColors.current
    val context = LocalContext.current

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // 1. Master Toggle
        SettingsGroup {
            SettingsToggleItem(
                title = "Enable Voice Typing",
                subtitle = "Show microphone voice key on keyboard toolbar for dictation",
                icon = Icons.Outlined.Mic,
                checked = preferences.voiceTypingEnabled,
                position = GroupPosition.TOP,
                onCheckedChange = onUpdateVoiceTypingEnabled
            )
            SettingsToggleItem(
                title = "Spoken Punctuation",
                subtitle = "Pause, then say only a mark's name: দাড়ি, কমা, কোলন, সেমিকোলন, প্রশ্নবোধক, বিস্ময়বোধক, হাইফেন, ড্যাশ, স্ল্যাশ, or full stop, question mark, exclamation mark",
                checked = preferences.voiceSpokenPunctuation,
                position = GroupPosition.BOTTOM,
                onCheckedChange = onUpdateVoiceSpokenPunctuation
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 2. Provider Selection
        SettingsCategoryHeader(title = "Speech Recognition Provider")

        SettingsGroup {
            SettingsRadioOption(
                title = "Google Speech Recognizer",
                subtitle = "Default speech recognition engine with live continuous dictation",
                selected = preferences.voiceTypingProvider == KiebordPreferences.VOICE_PROVIDER_GOOGLE,
                position = if (OfflineVoiceModel.supported) GroupPosition.TOP else GroupPosition.ALONE,
                onSelect = { onUpdateVoiceTypingProvider(KiebordPreferences.VOICE_PROVIDER_GOOGLE) }
            )

            if (OfflineVoiceModel.supported) {
                SettingsRadioOption(
                    title = "Offline (experimental)",
                    subtitle = "Telegram TinyASR on your phone. Google is used for languages without a model.",
                    selected = preferences.voiceTypingProvider == KiebordPreferences.VOICE_PROVIDER_OFFLINE,
                    position = GroupPosition.BOTTOM,
                    onSelect = { onUpdateVoiceTypingProvider(KiebordPreferences.VOICE_PROVIDER_OFFLINE) }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (OfflineVoiceModel.supported && preferences.voiceTypingProvider == KiebordPreferences.VOICE_PROVIDER_OFFLINE) {
            SettingsGroup {
                SettingsToggleItem(
                    title = "Automatic Punctuation (offline)",
                    subtitle = "Off: a mark is typed only when you say its name",
                    checked = preferences.voiceAutoPunctuation,
                    position = GroupPosition.ALONE,
                    onCheckedChange = onUpdateVoiceAutoPunctuation
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            OfflineModelCard(preferences.voiceOfflineLanguage, onUpdateVoiceOfflineLanguage)
            Spacer(modifier = Modifier.height(20.dp))
        }

        // 3. Microphone Permission Status Card
        SettingsCategoryHeader(title = "Microphone Permission")

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (hasMicPermission) colors.activeCardBg else colors.warningCardBg
            ),
            border = BorderStroke(
                1.dp,
                if (hasMicPermission) colors.activeCardBorder else colors.warningCardBorder
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (hasMicPermission) Icons.Outlined.CheckCircle else Icons.Outlined.MicOff,
                    contentDescription = null,
                    tint = if (hasMicPermission) colors.activeCardIcon else colors.warningCardText,
                    modifier = Modifier.size(32.dp)
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasMicPermission) "Microphone Access Granted" else "Microphone Permission Needed",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasMicPermission) colors.activeCardText else colors.warningCardText
                    )
                    Text(
                        text = if (hasMicPermission) {
                            "Ready to transcribe voice according to your current keyboard layout language."
                        } else {
                            "Microphone access is required to capture audio for speech recognition."
                        },
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = if (hasMicPermission) colors.activeCardSubtext else colors.warningCardSubtext,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (!hasMicPermission) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        shape = CircleShape,
                        modifier = Modifier.height(36.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.warningBtnBg,
                            contentColor = colors.warningBtnText
                        )
                    ) {
                        Text(
                            text = "Grant",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

/** The offline speech models: which language to speak, and download or removal of each. */
@Composable
private fun OfflineModelCard(chosen: String, onChoose: (String) -> Unit) {
    val context = LocalContext.current
    val colors = LocalSettingsColors.current
    val state by OfflineVoiceModel.state.collectAsState()
    var showMore by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { OfflineVoiceModel.refresh(context) }

    val all = OfflineVoiceModel.LANGUAGES
    val downloaded = all.filter { it.pack.id in state.ready }
    // a chosen language whose model was deleted behaves like "follow the keyboard"
    val current = chosen.takeIf { code -> downloaded.any { it.code == code } }.orEmpty()

    SettingsCategoryHeader(title = "Offline Voice Language")
    SettingsGroup {
        SettingsRadioOption(
            title = "Follow the keyboard layout",
            subtitle = "Speak the language of the layout in use",
            selected = current.isEmpty(),
            position = if (downloaded.isEmpty()) GroupPosition.ALONE else GroupPosition.TOP,
            onSelect = { onChoose("") }
        )
        downloaded.forEachIndexed { index, language ->
            SettingsRadioOption(
                title = language.label,
                subtitle = "",
                selected = current == language.code,
                position = if (index == downloaded.lastIndex) GroupPosition.BOTTOM else GroupPosition.MIDDLE,
                onSelect = { onChoose(language.code) }
            )
        }
    }

    Spacer(modifier = Modifier.height(20.dp))
    SettingsCategoryHeader(title = "Offline Models")
    SettingsGroup {
        SettingsItemCard(position = GroupPosition.ALONE) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                Text(
                    text = "Each model is downloaded once from GitHub and works without internet.",
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )
                // languages in one file are one row: they are downloaded and deleted together
                val rows = all.groupBy { it.pack.id }.values.toList()
                val shown = if (showMore) rows else rows.filter { row ->
                    row.any { it.code == "bn" } || row.first().pack.id in state.ready
                }
                shown.forEach { row ->
                    val pack = row.first().pack
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = row.joinToString { it.label }, fontSize = 14.sp, color = colors.textPrimary)
                            Text(
                                text = when {
                                    state.failed == pack.id -> "Failed: ${state.error}"
                                    else -> "${(pack.size + 500_000) / 1_000_000} MB"
                                },
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                        when {
                            state.downloading == pack.id -> Text("${state.percent}%", fontSize = 13.sp, color = colors.accent)
                            pack.id in state.ready -> TextButton(onClick = { OfflineVoiceModel.delete(context, pack) }) {
                                Text("Delete")
                            }
                            else -> TextButton(
                                enabled = state.downloading == null,
                                onClick = { OfflineVoiceModel.download(context, pack) }
                            ) { Text("Download") }
                        }
                    }
                }
                TextButton(onClick = { showMore = !showMore }) {
                    Text(if (showMore) "Show less" else "More Languages")
                }
            }
        }
    }
}
