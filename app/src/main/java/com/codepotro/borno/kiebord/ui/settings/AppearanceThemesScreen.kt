package com.codepotro.borno.kiebord.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codepotro.borno.common.model.ShiftState
import com.codepotro.borno.data.layout.PredefinedLayouts
import com.codepotro.borno.data.prefs.KiebordPreferences
import com.codepotro.borno.feature.ime.ui.KeyboardRootView
import com.codepotro.borno.feature.ime.ui.ScaledKeyboardPreview
import com.codepotro.borno.theme.KiebordTheme
import com.codepotro.borno.theme.ThemeCategory
import com.codepotro.borno.theme.ThemeColorUtils
import com.codepotro.borno.theme.ThemeOptionItem
import com.codepotro.borno.theme.ThemeRepository

private data class PendingImportData(
    val option: ThemeOptionItem,
    val rawJson: String? = null,
    val stagingDir: java.io.File? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceThemesScreen(
    preferences: KiebordPreferences,
    onUpdateTheme: (String) -> Unit,
    onUpdateHeightScale: (Float) -> Unit = {},
    onUpdateShowKeyBorders: (Boolean) -> Unit,
    onUpdateShowKeyShadows: (Boolean) -> Unit = {},
    pendingImportUri: Uri? = null,
    onClearPendingImportUri: () -> Unit = {},
    onOpenThemeDesigner: (editingThemeId: String?) -> Unit = {},
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val themeRepo = remember(context) { ThemeRepository.getInstance(context) }
    var reloadTrigger by remember { mutableStateOf(0) }
    val isSystemDark = isSystemInDarkTheme()
    val allThemes = remember(reloadTrigger, isSystemDark) { themeRepo.getAvailableThemes(context, isDark = isSystemDark) }

    val scrollState = rememberScrollState()
    var previewThemeOption by remember { mutableStateOf<ThemeOptionItem?>(null) }
    var pendingImportTheme by remember { mutableStateOf<PendingImportData?>(null) }
    var showCreatePopup by remember { mutableStateOf(false) }
    val colors = LocalSettingsColors.current
    val scope = rememberCoroutineScope()

    fun processThemeUri(uri: Uri, onCompleted: (() -> Unit)? = null) {
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes()
                    }
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    val parseResult = withContext(Dispatchers.IO) {
                        themeRepo.parseThemeBytes(bytes)
                    }
                    parseResult.onSuccess { bundle ->
                        if (bundle.definitions.isNotEmpty()) {
                            val firstDef = bundle.definitions.first()
                            val richSpec = themeRepo.getRichTheme(firstDef.id)
                            val scheme = themeRepo.getColorScheme(firstDef.id)
                            val previewItem = ThemeOptionItem(
                                id = firstDef.id,
                                name = firstDef.name,
                                description = "Custom Borno theme (${if (richSpec?.schemaVersion == 2) "v2" else "v1"})",
                                scheme = scheme,
                                isCustom = true,
                                category = ThemeCategory.CUSTOM
                            )
                            previewThemeOption = null
                            val rawJson = if (bundle.stagingDir == null) bytes.toString(Charsets.UTF_8) else null
                            pendingImportTheme = PendingImportData(
                                option = previewItem,
                                rawJson = rawJson,
                                stagingDir = bundle.stagingDir
                            )
                        } else {
                            Toast.makeText(context, "No themes found in file", Toast.LENGTH_SHORT).show()
                        }
                    }.onFailure { err ->
                        Toast.makeText(context, "Invalid theme file: ${err.message ?: "Parse error"}", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error reading file: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                onCompleted?.invoke()
            }
        }
    }

    LaunchedEffect(pendingImportUri) {
        val uri = pendingImportUri ?: return@LaunchedEffect
        processThemeUri(uri) {
            onClearPendingImportUri()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            processThemeUri(uri)
        }
    }

    val otherCategories = listOf(
        ThemeCategory.BORNO_GRADIENT,
        ThemeCategory.BORNO_COLORS
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 32.dp)
    ) {
        // 1. Originals Section
        val originalThemes = allThemes.filter { it.category == ThemeCategory.ORIGINALS }
        if (originalThemes.isNotEmpty()) {
            Text(
                text = "Originals",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 14.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                originalThemes.chunked(3).forEach { rowThemes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowThemes.forEach { themeOption ->
                            val isSelected = preferences.theme == themeOption.id
                            AbstractThemeCard(
                                themeOption = themeOption,
                                isSelected = isSelected,
                                showKeyBorders = preferences.showKeyBorders,
                                showKeyShadows = preferences.showKeyShadows,
                                modifier = Modifier.weight(1f),
                                onSelect = { previewThemeOption = themeOption }
                            )
                        }
                        repeat(3 - rowThemes.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 2. NBoard Exclusive Section
        val nboardExclusiveThemes = allThemes.filter { it.category == ThemeCategory.NBOARD_EXCLUSIVE }
        if (nboardExclusiveThemes.isNotEmpty()) {
            Text(
                text = "NBoard Exclusive",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 14.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                nboardExclusiveThemes.chunked(3).forEach { rowThemes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowThemes.forEach { themeOption ->
                            val isSelected = preferences.theme == themeOption.id
                            AbstractThemeCard(
                                themeOption = themeOption,
                                isSelected = isSelected,
                                showKeyBorders = preferences.showKeyBorders,
                                showKeyShadows = preferences.showKeyShadows,
                                modifier = Modifier.weight(1f),
                                onSelect = { previewThemeOption = themeOption }
                            )
                        }
                        repeat(3 - rowThemes.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 3. Custom Themes Section (Right Below Originals!)
        val customThemes = allThemes.filter { it.category == ThemeCategory.CUSTOM }
        Text(
            text = "Custom Themes",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 14.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val totalItems = 1 + customThemes.size
            val numRows = (totalItems + 2) / 3
            for (rowIndex in 0 until numRows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    for (colIndex in 0 until 3) {
                        val itemIndex = rowIndex * 3 + colIndex
                        if (itemIndex == 0) {
                            BlankThemePlusCard(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (com.codepotro.borno.theme.designer.ThemeDesignerRegistry.isAvailable) {
                                        showCreatePopup = true
                                    } else {
                                        importLauncher.launch(arrayOf("*/*"))
                                    }
                                }
                            )
                        } else if (itemIndex - 1 < customThemes.size) {
                            val themeOption = customThemes[itemIndex - 1]
                            val isSelected = preferences.theme == themeOption.id
                            AbstractThemeCard(
                                themeOption = themeOption,
                                isSelected = isSelected,
                                showKeyBorders = preferences.showKeyBorders,
                                showKeyShadows = preferences.showKeyShadows,
                                modifier = Modifier.weight(1f),
                                onSelect = { previewThemeOption = themeOption }
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        val adaptiveThemes = allThemes.filter { it.category == ThemeCategory.ADAPTIVE }
        if (adaptiveThemes.isNotEmpty()) {
            Text(
                text = "Adaptive",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 14.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                adaptiveThemes.chunked(3).forEach { rowThemes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowThemes.forEach { themeOption ->
                            val isSelected = preferences.theme == themeOption.id
                            AbstractThemeCard(
                                themeOption = themeOption,
                                isSelected = isSelected,
                                showKeyBorders = preferences.showKeyBorders,
                                showKeyShadows = preferences.showKeyShadows,
                                modifier = Modifier.weight(1f),
                                onSelect = { previewThemeOption = themeOption }
                            )
                        }
                        repeat(3 - rowThemes.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 3. Other Categories: Gradients, Colors
        for (category in otherCategories) {
            val categoryThemes = allThemes.filter { it.category == category }
            if (categoryThemes.isNotEmpty()) {
                Text(
                    text = category.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(start = 18.dp, top = 22.dp, bottom = 14.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    categoryThemes.chunked(3).forEach { rowThemes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            rowThemes.forEach { themeOption ->
                                val isSelected = preferences.theme == themeOption.id
                                AbstractThemeCard(
                                    themeOption = themeOption,
                                    isSelected = isSelected,
                                    showKeyBorders = preferences.showKeyBorders,
                                    showKeyShadows = preferences.showKeyShadows,
                                    modifier = Modifier.weight(1f),
                                    onSelect = { previewThemeOption = themeOption }
                                )
                            }
                            repeat(3 - rowThemes.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    previewThemeOption?.let { currentPreview ->
        var previewShowKeyBorders by remember(currentPreview.id, preferences.showKeyBorders) {
            mutableStateOf(preferences.showKeyBorders)
        }
        var previewShowKeyShadows by remember(currentPreview.id, preferences.showKeyShadows) {
            mutableStateOf(preferences.showKeyShadows)
        }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { previewThemeOption = null },
            sheetState = sheetState,
            containerColor = colors.cardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            val isAdaptive = KiebordPreferences.isAdaptiveTheme(currentPreview.id)
            val resolvedPreview = if (isAdaptive) {
                val freshScheme = themeRepo.getColorScheme(currentPreview.id, context, isDark = isSystemDark)
                remember(currentPreview.id, freshScheme, isSystemDark) {
                    currentPreview.copy(scheme = freshScheme)
                }
            } else {
                currentPreview
            }

            ThemePreviewBottomSheetContent(
                themeOption = resolvedPreview,
                preferences = preferences,
                showKeyBorders = previewShowKeyBorders,
                showKeyShadows = previewShowKeyShadows,
                onToggleKeyBorders = { previewShowKeyBorders = it },
                onToggleKeyShadows = { previewShowKeyShadows = it },
                onApplyTheme = {
                    onUpdateTheme(currentPreview.id)
                    onUpdateShowKeyBorders(previewShowKeyBorders)
                    onUpdateShowKeyShadows(previewShowKeyShadows)
                    previewThemeOption = null
                },
                onEditTheme = if (currentPreview.isCustom && com.codepotro.borno.theme.designer.ThemeDesignerRegistry.isAvailable) {
                    {
                        val targetId = currentPreview.id
                        previewThemeOption = null
                        onOpenThemeDesigner(targetId)
                    }
                } else null,
                onShareTheme = if (currentPreview.isCustom) {
                    {
                        val targetId = currentPreview.id
                        val targetName = currentPreview.name
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                themeRepo.exportThemeFileForSharing(targetId)
                            }
                            result.onSuccess { exportedFile ->
                                try {
                                    val shareUri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        exportedFile
                                    )
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/octet-stream"
                                        putExtra(Intent.EXTRA_STREAM, shareUri)
                                        putExtra(Intent.EXTRA_SUBJECT, "$targetName.bornothemepack")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(sendIntent, "Share $targetName")
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not share theme: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }.onFailure { err ->
                                Toast.makeText(context, "Export failed: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                } else null,
                onDeleteTheme = if (currentPreview.isCustom) {
                    {
                        val targetId = currentPreview.id
                        val targetName = currentPreview.name
                        themeRepo.deleteCustomTheme(targetId)
                        if (preferences.theme == targetId) {
                            onUpdateTheme(KiebordPreferences.THEME_DEFAULT_DARK)
                        }
                        reloadTrigger++
                        previewThemeOption = null
                        Toast.makeText(context, "Deleted $targetName", Toast.LENGTH_SHORT).show()
                    }
                } else null
            )
        }
    }

    pendingImportTheme?.let { currentPending ->
        var importShowKeyBorders by remember(currentPending.option.id, preferences.showKeyBorders) {
            mutableStateOf(preferences.showKeyBorders)
        }
        var importShowKeyShadows by remember(currentPending.option.id, preferences.showKeyShadows) {
            mutableStateOf(preferences.showKeyShadows)
        }
        val importSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = {
                currentPending.stagingDir?.let { try { it.deleteRecursively() } catch (_: Exception) {} }
                pendingImportTheme = null
            },
            sheetState = importSheetState,
            containerColor = colors.cardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            ThemePreviewBottomSheetContent(
                themeOption = currentPending.option,
                preferences = preferences,
                showKeyBorders = importShowKeyBorders,
                showKeyShadows = importShowKeyShadows,
                onToggleKeyBorders = { importShowKeyBorders = it },
                onToggleKeyShadows = { importShowKeyShadows = it },
                onApplyTheme = {},
                isImportMode = true,
                onCancelImport = {
                    currentPending.stagingDir?.let { try { it.deleteRecursively() } catch (_: Exception) {} }
                    pendingImportTheme = null
                },
                onConfirmImport = {
                    if (currentPending.stagingDir != null) {
                        val res = themeRepo.importStagedTheme(currentPending.option.id, currentPending.stagingDir)
                        res.onSuccess { importedItem ->
                            reloadTrigger++
                            onUpdateTheme(importedItem.id)
                            onUpdateShowKeyBorders(importShowKeyBorders)
                            onUpdateShowKeyShadows(importShowKeyShadows)
                            Toast.makeText(context, "Imported ${importedItem.name}", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, "Import failed: ${err.message ?: "Invalid theme package"}", Toast.LENGTH_LONG).show()
                        }
                    } else if (!currentPending.rawJson.isNullOrBlank()) {
                        val res = themeRepo.importTheme(currentPending.rawJson)
                        res.onSuccess { importedList ->
                            reloadTrigger++
                            if (importedList.isNotEmpty()) {
                                val first = importedList.first()
                                onUpdateTheme(first.id)
                                onUpdateShowKeyBorders(importShowKeyBorders)
                                onUpdateShowKeyShadows(importShowKeyShadows)
                                Toast.makeText(context, "Imported ${first.name}", Toast.LENGTH_SHORT).show()
                            }
                        }.onFailure { err ->
                            Toast.makeText(context, "Import failed: ${err.message ?: "Invalid theme file"}", Toast.LENGTH_LONG).show()
                        }
                    }
                    pendingImportTheme = null
                }
            )
        }
    }

    if (showCreatePopup) {
        AlertDialog(
            onDismissRequest = { showCreatePopup = false },
            containerColor = colors.cardBackground,
            title = {
                Text(
                    text = "New Theme",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Choose an option to add a keyboard theme:",
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Button 1: Import (.bornotheme) - Squared Button
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (colors.isDark) Color(0xFF22242A) else Color(0xFFF1F3F9))
                                .border(1.5.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                .clickable {
                                    showCreatePopup = false
                                    importLauncher.launch(arrayOf("*/*"))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FileDownload,
                                        contentDescription = "Import",
                                        tint = colors.accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Import",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Theme File",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Button 2: Create Theme - Squared Button
                        if (com.codepotro.borno.theme.designer.ThemeDesignerRegistry.isAvailable) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (colors.isDark) Color(0xFF22242A) else Color(0xFFF1F3F9))
                                    .border(1.5.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                                    .clickable {
                                        showCreatePopup = false
                                        onOpenThemeDesigner(null)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(if (colors.isDark) Color(0xFF2C2C32) else Color(0xFFE2E2EC)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Palette,
                                            contentDescription = "Create",
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Create",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Theme Studio",
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showCreatePopup = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun BlankThemePlusCard(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalSettingsColors.current
    val cardShape = RoundedCornerShape(20.dp)
    val borderColor = if (colors.isDark) Color(0x18FFFFFF) else Color(0x0E000000)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.3f)
            .shadow(
                elevation = 2.dp,
                shape = cardShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.25f)
            )
            .clip(cardShape)
            .background(colors.cardBackground)
            .border(width = 1.dp, color = borderColor, shape = cardShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = "Create Theme",
            tint = colors.textSecondary,
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
private fun AbstractThemeCard(
    themeOption: ThemeOptionItem,
    isSelected: Boolean,
    showKeyBorders: Boolean = true,
    showKeyShadows: Boolean = true,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit
) {
    val colors = LocalSettingsColors.current
    val scheme = themeOption.scheme

    val gradientBrush = remember(scheme) {
        scheme.themeSpec?.background?.gradient?.toBrush(androidx.compose.ui.geometry.Size(200f, 150f))
    }

    val cardShape = RoundedCornerShape(20.dp)
    val cardBorderColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else if (colors.isDark) Color(0x18FFFFFF) else Color(0x0E000000),
        animationSpec = tween(durationMillis = 200),
        label = "themeBorder"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.3f)
            .shadow(
                elevation = if (isSelected) 4.dp else 2.dp,
                shape = cardShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.25f)
            )
            .clip(cardShape)
            .then(
                if (gradientBrush != null) {
                    Modifier.background(gradientBrush)
                } else {
                    Modifier.background(scheme.containerBackground)
                }
            )
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = cardBorderColor,
                shape = cardShape
            )
            .clickable(onClick = onSelect)
    ) {
        val imageSpec = scheme.themeSpec?.background?.image
        if (imageSpec != null) {
            com.codepotro.borno.theme.ThemeImageBackgroundView(
                spec = imageSpec,
                modifier = Modifier.fillMaxSize()
            )
        }

        val cardWidth = maxWidth
        val cardHeight = maxHeight

        val keyHeight = cardHeight * 0.15f
        val bottomMargin = cardHeight * 0.14f
        val sideMargin = cardWidth * 0.14f
        val keyGap = 6.dp

        val keyShape = RoundedCornerShape(4.dp)
        val keyBorderColor = scheme.keyBorder
        val hasStroke = showKeyBorders && keyBorderColor != Color.Transparent && keyBorderColor.alpha > 0.05f

        val keyShadowColor = scheme.keyShadow
        val hasShadow = showKeyShadows && keyShadowColor != Color.Transparent && keyShadowColor.alpha > 0.05f

        val spaceHex = scheme.themeSpec?.spaceKey?.background ?: scheme.themeSpec?.characterKey?.background
        val spaceColor = if (spaceHex != null) ThemeColorUtils.parseHexColor(spaceHex, scheme.keyBackground) else scheme.keyBackground

        val enterHex = scheme.themeSpec?.actionKey?.background
        val enterColor = when {
            enterHex != null -> ThemeColorUtils.parseHexColor(enterHex, scheme.accentColor)
            scheme.isAdaptive -> scheme.actionKeyBackground
            else -> scheme.accentColor
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(start = sideMargin, end = sideMargin, bottom = bottomMargin)
                .height(keyHeight),
            horizontalArrangement = Arrangement.spacedBy(keyGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .then(
                        if (hasShadow) {
                            Modifier.shadow(
                                elevation = 1.dp,
                                shape = keyShape,
                                clip = false,
                                ambientColor = keyShadowColor,
                                spotColor = keyShadowColor
                            )
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (hasStroke) {
                            Modifier.border(0.75.dp, keyBorderColor, keyShape)
                        } else {
                            Modifier
                        }
                    )
                    .clip(keyShape)
                    .background(spaceColor)
            )

            Box(
                modifier = Modifier
                    .weight(0.14f)
                    .fillMaxHeight()
                    .then(
                        if (hasShadow) {
                            Modifier.shadow(
                                elevation = 1.dp,
                                shape = keyShape,
                                clip = false,
                                ambientColor = keyShadowColor,
                                spotColor = keyShadowColor
                            )
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (hasStroke) {
                            Modifier.border(0.75.dp, keyBorderColor, keyShape)
                        } else {
                            Modifier
                        }
                    )
                    .clip(keyShape)
                    .background(enterColor)
            )
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .border(1.5.dp, Color.White, CircleShape)
                    .align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewBottomSheetContent(
    themeOption: ThemeOptionItem,
    preferences: KiebordPreferences,
    showKeyBorders: Boolean,
    showKeyShadows: Boolean,
    onToggleKeyBorders: (Boolean) -> Unit,
    onToggleKeyShadows: (Boolean) -> Unit,
    onApplyTheme: () -> Unit,
    onEditTheme: (() -> Unit)? = null,
    onShareTheme: (() -> Unit)? = null,
    onDeleteTheme: (() -> Unit)? = null,
    isImportMode: Boolean = false,
    onCancelImport: (() -> Unit)? = null,
    onConfirmImport: (() -> Unit)? = null
) {
    val colors = LocalSettingsColors.current

    val themeHasShadow = remember(themeOption.scheme) {
        val s = themeOption.scheme
        s.keyShadow.alpha > 0.01f ||
            (s.themeSpec?.characterKey?.shadow != null &&
             (s.themeSpec?.characterKey?.shadow?.elevationDp ?: 0f) > 0f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isImportMode) "Import: ${themeOption.name}" else themeOption.name,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            modifier = Modifier.padding(bottom = 14.dp)
        )

        KiebordTheme(colorScheme = themeOption.scheme) {
            BoxWithConstraints(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth(0.85f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
                    .background(themeOption.scheme.containerBackground)
            ) {
                val screenWidth = LocalConfiguration.current.screenWidthDp.dp
                val baseWidth = if (screenWidth > 500.dp) 390.dp else screenWidth
                val fullRowHeight = if (preferences.showNumberRow) 54.dp else 61.dp
                val targetRowHeight = fullRowHeight * preferences.keyboardHeightScale

                ScaledKeyboardPreview(
                    baseWidth = baseWidth,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KeyboardRootView(
                        layout = PredefinedLayouts.EnglishQwerty,
                        shiftState = ShiftState.UNSHIFTED,
                        onKeyTap = {},
                        onKeyLongPress = {},
                        showKeyBorders = showKeyBorders,
                        showKeyShadows = showKeyShadows,
                        defaultShowNumberRow = preferences.showNumberRow,
                        showGlobeKey = preferences.showGlobeKey,
                        showEmojiKey = preferences.showEmojiKey,
                        defaultShowSecondaryKeys = false,
                        defaultShowKeyPopups = false,
                        enablePopupHeadroom = false,
                        initialRowHeight = targetRowHeight,
                        heightScalePortrait = preferences.keyboardHeightScale,
                        applySystemInsets = false,
                        isInteractive = false,
                        navBarBottomInset = 0.dp
                    )
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            SettingsGroup(spacing = 2.dp) {
                SettingsToggleItem(
                    title = "Key Borders",
                    checked = showKeyBorders,
                    position = if (themeHasShadow) GroupPosition.TOP else GroupPosition.ALONE,
                    verticalPadding = 6.dp,
                    onCheckedChange = onToggleKeyBorders
                )
                if (themeHasShadow) {
                    SettingsToggleItem(
                        title = "Key Shadows",
                        checked = showKeyShadows,
                        position = GroupPosition.BOTTOM,
                        verticalPadding = 8.dp,
                        onCheckedChange = onToggleKeyShadows
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (isImportMode) {
                Button(
                    onClick = { onConfirmImport?.invoke() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent
                    )
                ) {
                    Text(
                        text = "Import Theme",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (colors.isDark) Color(0xFF0F141C) else Color.White
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { onCancelImport?.invoke() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (colors.isDark) Color(0xFF2C2C32) else Color(0xFFE0E2EC),
                        contentColor = colors.textPrimary
                    )
                ) {
                    Text(
                        text = "Cancel",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }
            } else {
                Button(
                    onClick = onApplyTheme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent
                    )
                ) {
                    Text(
                        text = "Apply Theme",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (colors.isDark) Color(0xFF0F141C) else Color.White
                    )
                }

                if (onEditTheme != null || onShareTheme != null || onDeleteTheme != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val neutralCircleBg = if (colors.isDark) Color(0xFF2C2C32) else Color(0xFFE0E2EC)

                        if (onEditTheme != null) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(neutralCircleBg)
                                    .border(1.dp, colors.cardBorder, CircleShape)
                                    .clickable(onClick = onEditTheme),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit Theme",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        if (onShareTheme != null) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(neutralCircleBg)
                                    .border(1.dp, colors.cardBorder, CircleShape)
                                    .clickable(onClick = onShareTheme),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "Share Theme",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        if (onDeleteTheme != null) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE53935))
                                    .clickable(onClick = onDeleteTheme),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete Theme",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getFileName(context: android.content.Context, uri: Uri): String? {
    if (uri.scheme == "content") {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
                return cursor.getString(nameIndex)
            }
        }
    }
    return uri.lastPathSegment
}
