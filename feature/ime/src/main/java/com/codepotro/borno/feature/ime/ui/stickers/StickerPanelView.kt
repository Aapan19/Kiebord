package com.codepotro.borno.feature.ime.ui.stickers

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.codepotro.borno.data.sticker.StickerIndex
import com.codepotro.borno.data.sticker.StickerStore
import com.codepotro.borno.theme.KiebordTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val RECENT_TAB = ""

/** What the panel is asking to confirm before removing something. */
private data class PendingRemoval(val pack: String, val file: String?)

/** The user's own GIFs and stickers: a row of packs, a grid, and the way back to the keys. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerPanelView(
    onSend: (String) -> Unit,
    onAdd: (pack: String?) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    height: Dp,
    modifier: Modifier = Modifier
) {
    val colorScheme = KiebordTheme.colorScheme
    val context = LocalContext.current
    val store = remember { StickerStore.getInstance(context) }
    val revision by store.revision.collectAsState()
    val index by produceState<StickerIndex?>(initialValue = null, revision) {
        value = withContext(Dispatchers.IO) { store.index() }
    }
    var chosenTab by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<PendingRemoval?>(null) }

    val loaded = index
    val packs = loaded?.packs.orEmpty()
    // Open on the recents once there are any, otherwise on the first pack.
    val tab = chosenTab?.takeIf { chosen -> chosen == RECENT_TAB || packs.any { it.name == chosen } }
        ?: if (loaded?.recents.isNullOrEmpty()) packs.firstOrNull()?.name ?: RECENT_TAB else RECENT_TAB
    val files = if (tab == RECENT_TAB) loaded?.recents.orEmpty()
    else packs.firstOrNull { it.name == tab }?.files.orEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(colorScheme.containerBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PanelChip("Recent", tab == RECENT_TAB) { chosenTab = RECENT_TAB; pending = null }
            packs.forEach { pack ->
                PanelChip(pack.name, tab == pack.name) { chosenTab = pack.name; pending = null }
            }
            PanelChip("+ New pack", false) { onAdd(null) }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 80.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (tab != RECENT_TAB) {
                    item(key = "add") { ActionTile("+ Add") { onAdd(tab) } }
                }
                items(files, key = { it }) { name ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colorScheme.keyForeground.copy(alpha = 0.08f))
                    ) {
                        StickerImage(store.file(name), Modifier.fillMaxSize().padding(4.dp))
                        // On top of the picture, which is an Android view and would take the touch.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .combinedClickable(
                                    onClick = { onSend(name) },
                                    onLongClick = {
                                        if (tab != RECENT_TAB) pending = PendingRemoval(tab, name)
                                    }
                                )
                        )
                    }
                }
                if (tab != RECENT_TAB) {
                    item(key = "delete-pack") { ActionTile("Delete pack") { pending = PendingRemoval(tab, null) } }
                }
                if (loaded != null && packs.isEmpty()) {
                    item(key = "add-first") { ActionTile("+ Add") { onAdd(StickerStore.DEFAULT_PACK) } }
                }
            }

            if (loaded != null && tab == RECENT_TAB && files.isEmpty()) {
                Text(
                    text = if (packs.isEmpty()) "Add your own GIFs and pictures with + Add"
                    else "Nothing sent yet",
                    color = colorScheme.keyForeground.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            }

            pending?.let { removal ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colorScheme.containerBackground.copy(alpha = 0.97f))
                        .clickable { },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (removal.file == null) "Delete the pack \"${removal.pack}\" and its stickers?"
                        else "Remove this from \"${removal.pack}\"?",
                        color = colorScheme.keyForeground,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row {
                        PanelChip("Cancel", false) { pending = null }
                        Spacer(modifier = Modifier.width(12.dp))
                        PanelChip(if (removal.file == null) "Delete" else "Remove", true) {
                            val file = removal.file
                            if (file == null) store.deletePack(removal.pack) else store.remove(removal.pack, file)
                            pending = null
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PanelChip("ABC", false, onClose)
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colorScheme.keyForeground.copy(alpha = 0.08f))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                    contentDescription = "Backspace",
                    tint = colorScheme.keyForeground
                )
            }
        }
    }
}

@Composable
private fun PanelChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colorScheme = KiebordTheme.colorScheme
    Box(
        modifier = Modifier
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) colorScheme.accentColor.copy(alpha = 0.25f)
                else colorScheme.keyForeground.copy(alpha = 0.08f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = colorScheme.keyForeground,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun ActionTile(label: String, onClick: () -> Unit) {
    val colorScheme = KiebordTheme.colorScheme
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(colorScheme.accentColor.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = colorScheme.keyForeground, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

/** A small preview, moving for GIFs on Android 9 and later and still on older phones. */
@Composable
private fun StickerImage(file: File, modifier: Modifier) {
    val context = LocalContext.current
    val drawable by produceState<Drawable?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 28) {
                    ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
                        var sample = 1
                        while (maxOf(info.size.width, info.size.height) / (sample * 2) >= PREVIEW_PX) sample *= 2
                        decoder.setTargetSampleSize(sample)
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.path, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PREVIEW_PX) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapDrawable(context.resources, BitmapFactory.decodeFile(file.path, options))
                }
            }.getOrNull()
        }
    }
    AndroidView(
        factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
        update = { view ->
            view.setImageDrawable(drawable)
            (drawable as? Animatable)?.start()
        },
        modifier = modifier
    )
}

private const val PREVIEW_PX = 240
