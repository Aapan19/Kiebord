package com.codepotro.borno.feature.ime.ui.translate

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.feature.ime.translate.TranslationException
import com.codepotro.borno.feature.ime.translate.TranslationManager
import com.codepotro.borno.feature.ime.translate.TranslatorEngine
import com.codepotro.borno.feature.ime.translate.TranslatorLanguage
import com.codepotro.borno.feature.ime.translate.TranslatorSettings
import com.codepotro.borno.theme.KiebordTheme
import kotlinx.coroutines.delay

/** How long the person must stop typing before an online translation request is sent. */
internal const val TRANSLATE_PAUSE_MS = 400L
/** Offline translation is free and instant, so it reacts faster. */
internal const val OFFLINE_PAUSE_MS = 250L
private const val POLL_MS = 150L
private const val MAX_CHARS = 1500

/**
 * Gboard-style translator. While this bar is open the keyboard types into the box shown here, and the
 * translation is written into the app's text field automatically after a short typing pause.
 * It does nothing in password fields.
 */
@Composable
fun TranslatorBar(
    inputText: () -> String,
    inputCursor: () -> Int,
    onCursorMove: (Int) -> Unit = {},
    isPasswordField: () -> Boolean,
    onTranslated: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    onSourceLanguage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = remember { TranslatorSettings.get(context) }
    val colors = KiebordTheme.colorScheme
    val fg = colors.keyForeground

    var source by remember { mutableStateOf(settings.source) }
    var target by remember { mutableStateOf(settings.target) }
    var picking by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(false) }
    var needsPackHelp by remember { mutableStateOf(false) }
    var usedEngine by remember { mutableStateOf<TranslatorEngine?>(null) }
    var fellBack by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // Bumped when the languages change so the same text is translated again.
    var languageVersion by remember { mutableStateOf(0) }

    // Switch the keyboard layout to the language being translated from (when such a layout is enabled).
    LaunchedEffect(source) { onSourceLanguage(source.code) }

    LaunchedEffect(languageVersion) {
        var lastSeen = "\u0000"
        var lastChangeAt = 0L
        var lastDone = ""
        while (true) {
            if (isPasswordField()) {
                locked = true; delay(POLL_MS); continue
            }
            locked = false
            val text = runCatching { inputText() }.getOrDefault("").take(MAX_CHARS)
            val now = System.currentTimeMillis()
            if (text != lastSeen) { lastSeen = text; lastChangeAt = now }
            if (text != lastDone) {
                if (text.isBlank()) {
                    onTranslated("")
                    message = null; lastDone = text; usedEngine = null
                } else {
                    val offline = (settings.engine == TranslatorEngine.ML_KIT || settings.engine == TranslatorEngine.BERGAMOT)
                    val pause = if (offline) OFFLINE_PAUSE_MS else TRANSLATE_PAUSE_MS
                    if (now - lastChangeAt >= pause) {
                        busy = true
                        needsPackHelp = false
                        try {
                            val result = TranslationManager.translate(context, text.trim(), source, target)
                            onTranslated(result.text)
                            usedEngine = result.engineUsed
                            fellBack = result.fellBack
                            message = null
                        } catch (e: TranslationException) {
                            needsPackHelp = e.message == "Language pack missing"
                            message = when {
                                needsPackHelp -> "Offline language pack missing. Download it in Settings."
                                e.kind == TranslationException.Kind.BAD_KEY -> "API key did not work. Check Settings."
                                e.kind == TranslationException.Kind.QUOTA -> "Usage limit reached. Try again later."
                                e.kind == TranslationException.Kind.NETWORK -> "Network problem."
                                else -> "Could not translate."
                            }
                        } catch (e: Exception) {
                            message = "Could not translate: " + e.javaClass.simpleName + " " + (e.message ?: "")
                        }
                        busy = false
                        lastDone = text
                    }
                }
            }
            delay(POLL_MS)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.containerBackground)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.weight(1f)) {}
            LangChip(source.englishName, fg) { picking = if (picking == "source") null else "source" }
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).clickable {
                    val s = source; source = target; target = s
                    settings.source = source; settings.target = target
                    languageVersion++
                },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Outlined.SwapHoriz, contentDescription = "Swap", tint = fg, modifier = Modifier.size(20.dp)) }
            LangChip(target.englishName, fg) { picking = if (picking == "target") null else "target" }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.Settings, contentDescription = "Translator settings", tint = fg.copy(alpha = 0.8f), modifier = Modifier.size(20.dp)) }
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = fg, modifier = Modifier.size(20.dp)) }
            }
        }

        if (picking != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TranslatorLanguage.values().forEach { lang ->
                    val selected = (if (picking == "source") source else target) == lang
                    LangChip(lang.englishName, fg, selected) {
                        if (picking == "source") { source = lang; settings.source = lang }
                        else { target = lang; settings.target = lang }
                        picking = null
                        languageVersion++
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        // The box the keyboard types into.
        val typed = inputText()
        val cursor = inputCursor().coerceIn(0, typed.length)
        val boxScroll = rememberScrollState()
        var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
        val blink = androidx.compose.animation.core.rememberInfiniteTransition(label = "caret")
        val caretAlpha by blink.animateFloat(
            initialValue = 1f, targetValue = 0f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.keyframes { durationMillis = 1000; 1f at 0; 1f at 500; 0f at 501; 0f at 1000 }
            ),
            label = "caretAlpha"
        )
        // Keep the caret in view when the text is longer than the box.
        LaunchedEffect(cursor, typed, layout) {
            val l = layout ?: return@LaunchedEffect
            if (typed.isEmpty()) return@LaunchedEffect
            val rect = l.getCursorRect(cursor.coerceIn(0, l.layoutInput.text.length))
            val viewport = boxScroll.viewportSize
            if (rect.bottom > boxScroll.value + viewport) boxScroll.animateScrollTo(rect.bottom.toInt() - viewport)
            else if (rect.top < boxScroll.value) boxScroll.animateScrollTo(rect.top.toInt())
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(fg.copy(alpha = 0.08f))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            when {
                locked -> Text("Translation is off in password fields", color = fg.copy(alpha = 0.6f), fontSize = 15.sp)
                typed.isEmpty() -> {
                    Text("Type here to translate", color = fg.copy(alpha = 0.5f), fontSize = 15.sp)
                    // Caret at the start of the empty box.
                    Box(Modifier.width(2.dp).height(20.dp).background(fg.copy(alpha = caretAlpha)))
                }
                else -> Box(Modifier.heightIn(max = 96.dp).verticalScroll(boxScroll)) {
                    androidx.compose.foundation.text.BasicText(
                        typed,
                        style = androidx.compose.ui.text.TextStyle(color = fg, fontSize = 16.sp),
                        onTextLayout = { layout = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(typed) {
                                detectTapGestures { pos ->
                                    layout?.let { onCursorMove(it.getOffsetForPosition(pos)) }
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                layout?.let { l ->
                                    val r = l.getCursorRect(cursor.coerceIn(0, typed.length))
                                    drawRect(fg.copy(alpha = caretAlpha), topLeft = androidx.compose.ui.geometry.Offset(r.left, r.top), size = androidx.compose.ui.geometry.Size(2.dp.toPx(), r.height))
                                }
                            }
                    )
                }
            }
        }
        // Small line under the box: which engine is translating, or what went wrong.
        val infoLine = message ?: if (settings.showEngineName) engineLabel(settings, usedEngine, fellBack, busy) else null
        if (infoLine != null || needsPackHelp) Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                infoLine.orEmpty(),
                color = fg.copy(alpha = if (message != null) 0.9f else 0.55f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (needsPackHelp) {
                Text(
                    "Open", color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpenSettings() }.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private fun engineName(settings: TranslatorSettings, engine: TranslatorEngine): String = when (engine) {
    TranslatorEngine.ML_KIT -> "ML Kit (offline)"
    TranslatorEngine.BERGAMOT -> "Bergamot (offline)"
    TranslatorEngine.GOOGLE -> "Google Translate"
    TranslatorEngine.MYMEMORY -> "MyMemory (free)"
    TranslatorEngine.AUTOMATIC -> "Automatic"
    else -> engine.label.substringBefore(" (") + " · " + settings.model(engine)
}

private fun engineLabel(settings: TranslatorSettings, used: TranslatorEngine?, fellBack: Boolean, busy: Boolean): String {
    val base = if (used != null) engineName(settings, used) else engineName(settings, settings.engine)
    val suffix = when {
        busy -> " · translating…"
        fellBack -> " · fallback"
        else -> ""
    }
    return base + suffix
}

@Composable
private fun LangChip(text: String, fg: Color, selected: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        color = fg,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0x554F7CFF) else fg.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
