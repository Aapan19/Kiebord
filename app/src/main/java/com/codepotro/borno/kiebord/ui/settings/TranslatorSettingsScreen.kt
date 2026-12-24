package com.codepotro.borno.kiebord.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.Check
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.feature.ime.translate.API_KEY_INFOS
import com.codepotro.borno.feature.ime.translate.ApiKeyInfo
import com.codepotro.borno.feature.ime.translate.MlKitTranslator
import com.codepotro.borno.feature.ime.translate.BergamotModels
import com.codepotro.borno.feature.ime.translate.BergamotTranslator
import com.codepotro.borno.feature.ime.translate.OnlineTranslators
import com.codepotro.borno.feature.ime.translate.TranslationStyle
import com.codepotro.borno.feature.ime.translate.TranslationManager
import com.codepotro.borno.feature.ime.translate.TranslatorEngine
import com.codepotro.borno.feature.ime.translate.TranslatorLanguage
import com.codepotro.borno.feature.ime.translate.TranslatorSettings
import kotlinx.coroutines.launch

@Composable
private fun SettingsBox(content: @Composable () -> Unit) {
    val colors = LocalSettingsColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) { content() }
    }
}

@Composable
private fun SectionTitle(text: String, sub: String? = null) {
    val colors = LocalSettingsColors.current
    Text(text, color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    if (sub != null) {
        Spacer(Modifier.height(2.dp))
        Text(sub, color = colors.textSecondary, fontSize = 13.sp)
    }
    Spacer(Modifier.height(10.dp))
}

private fun engineEnabled(settings: TranslatorSettings, engine: TranslatorEngine): Boolean = when (engine) {
    TranslatorEngine.ML_KIT -> MlKitTranslator.AVAILABLE
    TranslatorEngine.BERGAMOT -> BergamotTranslator.AVAILABLE
    TranslatorEngine.MYMEMORY -> true
    TranslatorEngine.AUTOMATIC -> settings.anyKeyPresent() || MlKitTranslator.AVAILABLE || BergamotTranslator.AVAILABLE
    else -> settings.hasKey(engine)
}

private data class DropdownOption(val title: String, val note: String?, val enabled: Boolean)

/** A tappable field that shows the current choice and opens a menu of options. */
@Composable
private fun DropdownField(label: String, selected: String, options: List<DropdownOption>, onSelect: (Int) -> Unit) {
    val colors = LocalSettingsColors.current
    var open by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                .clickable { open = !open }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, color = colors.textSecondary, fontSize = 12.sp)
                Text(selected, color = colors.textPrimary, fontSize = 16.sp)
            }
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = colors.textSecondary)
        }
    // The list opens right under the field, inside the page, so it always appears where the field is.
    AnimatedVisibility(visible = open) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
        ) {
            options.forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider(color = colors.divider)
                val isSelected = option.title == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = option.enabled) { open = false; onSelect(index) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            option.title,
                            color = if (option.enabled) colors.textPrimary else colors.textSecondary.copy(alpha = 0.6f),
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (option.note != null) Text(option.note, color = colors.textSecondary, fontSize = 12.sp)
                    }
                    if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.textPrimary)
                }
            }
        }
    }
    }
}

@Composable
fun TranslatorSettingsScreen(onOpenApi: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalSettingsColors.current
    val settings = remember { TranslatorSettings.get(context) }
    val scope = rememberCoroutineScope()

    var engine by remember { mutableStateOf(settings.engine) }
    var source by remember { mutableStateOf(settings.source) }
    var target by remember { mutableStateOf(settings.target) }
    var style by remember { mutableStateOf(settings.style) }
    var showEngineName by remember { mutableStateOf(settings.showEngineName) }
    var picking by remember { mutableStateOf<String?>(null) }
    val packs = remember { mutableStateMapOf<TranslatorLanguage, String>() } // "yes" "no" "busy"
    var lastError by remember { mutableStateOf("") }
    var packTab by remember { mutableStateOf(if (MlKitTranslator.AVAILABLE || !BergamotTranslator.INCLUDED) 0 else 1) } // 0 = ML Kit, 1 = Bergamot
    val bPacks = remember { mutableStateMapOf<TranslatorLanguage, String>() } // "yes" "no" "busy"
    val bProgress = remember { mutableStateMapOf<TranslatorLanguage, Float>() }
    var bError by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        TranslatorLanguage.values().forEach { lang ->
            bPacks[lang] = if (BergamotModels.isPackReady(context, lang)) "yes" else "no"
        }
        TranslatorLanguage.values().forEach { lang ->
            packs[lang] = if (runCatching { MlKitTranslator.isPackDownloaded(lang) }.getOrDefault(false)) "yes" else "no"
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsBox {
            SectionTitle("Translation engine", "Default: Automatic. To use an online engine, add its key on the API page first.")
            DropdownField(
                label = "Engine",
                selected = if (engine == TranslatorEngine.AUTOMATIC) "Automatic (Default)" else engine.label,
                options = TranslatorEngine.values().map { e ->
                    val ok = engineEnabled(settings, e)
                    DropdownOption(if (e == TranslatorEngine.AUTOMATIC) "Automatic (Default)" else e.label, if (ok) null else if (e == TranslatorEngine.ML_KIT) "Only in the Full edition" else if (e == TranslatorEngine.BERGAMOT) (if (BergamotTranslator.INCLUDED) "Needs a 64-bit phone with Android 9 or newer" else "Only in the Full and Medium editions") else "Add an API key first", ok)
                },
                onSelect = { index ->
                    val e = TranslatorEngine.values().getOrNull(index)
                    if (e != null && engineEnabled(settings, e)) { engine = e; settings.engine = e }
                }
            )
            if (engine == TranslatorEngine.AUTOMATIC) {
                Spacer(Modifier.height(6.dp))
                Text("Tries online engines that have a key (Gemini, Groq, then the others). If none works (no key, expired key, server problem or no internet) it uses ML Kit, then Bergamot.", color = colors.textSecondary, fontSize = 12.sp)
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onOpenApi, modifier = Modifier.fillMaxWidth()) { Text("Add / verify API keys") }
        }

        SettingsBox {
            SectionTitle("Translation style", "Followed by the online AI engines (Gemini, Groq, OpenRouter, ChatGPT, Grok). ML Kit, Google Translate and MyMemory ignore it.")
            DropdownField(
                label = "Style",
                selected = style.label,
                options = TranslationStyle.values().map { DropdownOption(it.label, null, true) },
                onSelect = { index -> TranslationStyle.values().getOrNull(index)?.let { style = it; settings.style = it } }
            )
        }

        SettingsToggleItem(
            title = "Show engine and model name",
            subtitle = "Small line under the translator box, like \"Gemini · gemini-flash-lite-latest\". Errors are always shown.",
            checked = showEngineName,
            position = GroupPosition.ALONE,
            onCheckedChange = { showEngineName = it; settings.showEngineName = it }
        )

        SettingsBox {
            SectionTitle("Default languages")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { picking = "source" }, modifier = Modifier.weight(1f)) {
                    Text("From: ${source.englishName}")
                }
                OutlinedButton(onClick = { picking = "target" }, modifier = Modifier.weight(1f)) {
                    Text("To: ${target.englishName}")
                }
            }
        }

        if (!MlKitTranslator.AVAILABLE && !BergamotTranslator.INCLUDED) {
            SettingsBox {
                SectionTitle("Offline translation", "This is the Lite edition: it has online engines only, which keeps the app small. Install the Medium edition (Bergamot) or the Full edition (ML Kit and Bergamot) for offline translation.")
            }
        } else {
        if (BergamotTranslator.INCLUDED && MlKitTranslator.AVAILABLE) SettingsBox {
            SectionTitle("Offline language packs")
            TabRow(selectedTabIndex = packTab, containerColor = androidx.compose.ui.graphics.Color.Transparent) {
                Tab(selected = packTab == 0, onClick = { packTab = 0 }, text = { Text("ML Kit") })
                Tab(selected = packTab == 1, onClick = { packTab = 1 }, text = { Text("Bergamot") })
            }
        }
        if (packTab == 1) {
        if (BergamotTranslator.AVAILABLE) SettingsBox {
            SectionTitle("Bergamot language packs", "Free offline engine by Mozilla (open source). Each pack holds both directions with English and is about 40-90 MB, downloaded once over Wi-Fi/data. Other pairs go through English. Translation models: Mozilla Firefox Translations (MPL-2.0).")
            if (bError.isNotEmpty()) {
                Text(bError, color = colors.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
            }
            TranslatorLanguage.values().filter { it != TranslatorLanguage.ENGLISH }.forEachIndexed { index, lang ->
                if (index > 0) HorizontalDivider(color = colors.divider)
                val state = bPacks[lang] ?: "busy"
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${lang.englishName} · ${lang.nativeName}", color = colors.textPrimary, fontSize = 15.sp)
                        Text(
                            when (state) {
                                "yes" -> "Downloaded (" + (BergamotModels.packBytes(context, lang) / 1_000_000) + " MB)"
                                "busy" -> "Downloading… " + ((bProgress[lang] ?: 0f) * 100).toInt() + "%"
                                else -> "Not downloaded"
                            },
                            color = colors.textSecondary, fontSize = 12.sp
                        )
                    }
                    if (state == "yes") {
                        TextButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { runCatching { BergamotModels.deletePack(context, lang) } }
                                bPacks[lang] = if (BergamotModels.isPackReady(context, lang)) "yes" else "no"
                            }
                        }) { Text("Delete") }
                    } else if (state == "no") {
                        Button(onClick = {
                            bPacks[lang] = "busy"; bProgress[lang] = 0f; bError = ""
                            scope.launch {
                                val err = withContext(Dispatchers.IO) {
                                    runCatching { BergamotModels.downloadPack(context, lang) { f -> bProgress[lang] = f } }.exceptionOrNull()
                                }
                                bPacks[lang] = if (err == null) "yes" else "no"
                                if (err != null) bError = "Download failed: " + (err.message ?: err.javaClass.simpleName)
                            }
                        }) { Text("Download") }
                    }
                }
            }
        }
        else SettingsBox {
            SectionTitle("Bergamot is not available", "Bergamot needs a 64-bit phone (arm64) with Android 9 or newer.")
        }
        }
        if (packTab == 0) {
        if (!MlKitTranslator.AVAILABLE) {
            SettingsBox {
                SectionTitle("Offline translation", "This is the Medium edition: ML Kit is not included, which keeps the app small. Use Bergamot here or install the Full edition to use ML Kit.")
            }
        } else SettingsBox {
            SectionTitle("Offline language packs", "ML Kit needs a pack for each language to translate offline (about 30 MB each). English is built in.")
            if (lastError.isNotEmpty()) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(lastError, color = colors.textSecondary, fontSize = 11.sp)
                }
                Spacer(Modifier.height(10.dp))
            }
            TranslatorLanguage.values().forEachIndexed { index, lang ->
                if (index > 0) HorizontalDivider(color = colors.divider)
                val state = packs[lang] ?: "busy"
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${lang.englishName} · ${lang.nativeName}", color = colors.textPrimary, fontSize = 15.sp)
                        Text(
                            when (state) { "yes" -> "Downloaded"; "busy" -> "Please wait…"; else -> "Not downloaded" },
                            color = colors.textSecondary, fontSize = 12.sp
                        )
                    }
                    if (lang != TranslatorLanguage.ENGLISH) {
                        if (state == "yes") {
                            TextButton(onClick = {
                                packs[lang] = "busy"
                                scope.launch {
                                    runCatching { MlKitTranslator.deletePack(lang) }
                                    packs[lang] = if (runCatching { MlKitTranslator.isPackDownloaded(lang) }.getOrDefault(false)) "yes" else "no"
                                }
                            }) { Text("Delete") }
                        } else if (state == "no") {
                            Button(onClick = {
                                packs[lang] = "busy"
                                scope.launch {
                                    val err = runCatching { MlKitTranslator.downloadPack(lang) }.exceptionOrNull()
                                    packs[lang] = if (err == null) "yes" else "no"
                                    if (err != null) {
                                        lastError = android.util.Log.getStackTraceString(err).take(900)
                                        Toast.makeText(context, "Download failed: " + err.javaClass.simpleName, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }) { Text("Download") }
                        }
                    }
                }
            }
        }
        }
        }
        Spacer(Modifier.height(24.dp))
    }

    picking?.let { which ->
        AlertDialog(
            onDismissRequest = { picking = null },
            confirmButton = { TextButton(onClick = { picking = null }) { Text("Close") } },
            title = { Text(if (which == "source") "Translate from" else "Translate to") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TranslatorLanguage.values().forEach { lang ->
                        Text(
                            "${lang.englishName} · ${lang.nativeName}",
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (which == "source") { source = lang; settings.source = lang }
                                else { target = lang; settings.target = lang }
                                picking = null
                            }.padding(vertical = 10.dp),
                            fontSize = 16.sp
                        )
                    }
                }
            }
        )
    }
}

@Composable
fun ApiSettingsScreen(onBack: () -> Unit) {
    val colors = LocalSettingsColors.current
    val appContext = LocalContext.current
    val settings = remember { TranslatorSettings.get(appContext) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Keys stay on your phone. A key is sent only to the engine it belongs to when translating. " +
                "You can add more than one key per engine; if one runs out of quota, the next one is used.",
            color = colors.textSecondary, fontSize = 13.sp
        )
        API_KEY_INFOS.forEach { info -> ApiEngineCard(info, settings) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ApiEngineCard(info: ApiKeyInfo, settings: TranslatorSettings) {
    val context = LocalContext.current
    val colors = LocalSettingsColors.current
    val scope = rememberCoroutineScope()
    val engine = info.engine
    val isAi = engine in TranslatorEngine.aiEngines
    val isMyMemory = engine == TranslatorEngine.MYMEMORY

    val keys = remember {
        mutableStateListOf<String>().apply { addAll(settings.apiKeys(engine)); if (isEmpty()) add("") }
    }
    val statuses = remember {
        mutableStateListOf<String>().apply {
            keys.forEach { add(if (it.isNotBlank() && settings.isVerified(engine, it)) "✓ Verified" else "") }
        }
    }
    var busyIndex by remember { mutableStateOf(-1) }
    var model by remember { mutableStateOf(settings.model(engine)) }
    var pickModel by remember { mutableStateOf(false) }

    SettingsBox {
        SectionTitle(info.title, info.note)
        keys.forEachIndexed { index, k ->
            if (index > 0) Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = k,
                onValueChange = { v ->
                    keys[index] = v
                    statuses[index] = ""
                    if (!settings.setApiKeys(engine, keys.toList())) statuses[index] = "✗ Secure storage is unavailable on this phone, so the key was not saved"
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(if (isMyMemory) "Email (optional)" else if (keys.size > 1) "API key ${index + 1}" else "API key") },
                visualTransformation = if (isMyMemory) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = if (isMyMemory) KeyboardType.Email else KeyboardType.Password)
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (index == 0) {
                    OutlinedButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.keyPageUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }) { Text(if (isMyMemory) "Usage limits" else "Get API key") }
                }
                Button(enabled = (isMyMemory || k.isNotBlank()) && busyIndex == -1, onClick = {
                    val value = k.trim()
                    busyIndex = index
                    statuses[index] = "Verifying…"
                    scope.launch {
                        val r = TranslationManager.verifyKey(engine, value, settings.model(engine))
                        busyIndex = -1
                        val msg = if (r.isSuccess) {
                            settings.setVerified(engine, value, true)
                            "✓ Verified"
                        } else {
                            settings.setVerified(engine, value, false)
                            val e = r.exceptionOrNull()
                            "✗ Failed: " + (e?.message ?: e?.javaClass?.simpleName ?: "")
                        }
                        if (index < statuses.size) statuses[index] = msg
                    }
                }) { Text("Verify") }
                if (keys.size > 1) {
                    TextButton(onClick = {
                        keys.removeAt(index)
                        statuses.removeAt(index)
                        settings.setApiKeys(engine, keys.toList())
                    }) { Text("Remove") }
                }
            }
            if (statuses[index].isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(statuses[index], color = colors.textSecondary, fontSize = 13.sp)
            }
        }
        if (!isMyMemory && statuses.lastOrNull() == "✓ Verified" && keys.size < 5) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { keys.add(""); statuses.add("") }) { Text("+ Add another key") }
        }
        if (isAi) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = colors.divider)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Model", color = colors.textSecondary, fontSize = 12.sp)
                    Text(
                        model + if (settings.isCustomModel(engine)) "" else "  (default)",
                        color = colors.textPrimary, fontSize = 15.sp
                    )
                }
                OutlinedButton(onClick = { pickModel = true }) { Text("Change") }
            }
        }
    }

    if (pickModel) {
        ModelPickerDialog(
            engine = engine,
            firstKey = keys.firstOrNull { it.isNotBlank() }.orEmpty(),
            current = model,
            onPick = { chosen ->
                settings.setModel(engine, if (chosen == OnlineTranslators.defaultModel(engine)) null else chosen)
                model = settings.model(engine)
                pickModel = false
            },
            onDismiss = { pickModel = false }
        )
    }
}

@Composable
private fun ModelPickerDialog(
    engine: TranslatorEngine,
    firstKey: String,
    current: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var options by remember { mutableStateOf(OnlineTranslators.suggestedModels(engine)) }
    var note by remember { mutableStateOf("") }
    var fetching by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Choose model") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Button(enabled = firstKey.isNotBlank() && !fetching, onClick = {
                    fetching = true; note = "Fetching…"
                    scope.launch {
                        val r = TranslationManager.fetchModels(engine, firstKey)
                        fetching = false
                        val list = r.getOrNull()
                        if (!list.isNullOrEmpty()) { options = list; note = "${list.size} models available for your key" }
                        else note = "Could not fetch: " + (r.exceptionOrNull()?.message ?: "empty list")
                    }
                }) { Text("Fetch available models") }
                if (firstKey.isBlank()) Text("Add a key first to fetch the live list.", fontSize = 12.sp)
                if (note.isNotEmpty()) Text(note, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                options.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(m) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = m == current, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            m + if (m == OnlineTranslators.defaultModel(engine)) "  (default)" else "",
                            fontSize = 14.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = custom, onValueChange = { custom = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Or type a model name") }
                )
                TextButton(enabled = custom.isNotBlank(), onClick = { onPick(custom.trim()) }) { Text("Use this name") }
            }
        }
    )
}
