package com.codepotro.borno.feature.ime.ui.clipboard

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Shows a stored screenshot, decoded at a small size so the keyboard stays light. */
@Composable
fun ClipboardImage(file: File?, maxDim: Int, crop: Boolean, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, file, maxDim) {
        value = if (file == null) null else withContext(Dispatchers.IO) { decodeSampled(file, maxDim) }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = "Screenshot",
            modifier = modifier,
            contentScale = if (crop) ContentScale.Crop else ContentScale.Fit
        )
    } else {
        Box(modifier = modifier.background(Color(0x22FFFFFF)))
    }
}

private fun decodeSampled(file: File, maxDim: Int): ImageBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxDim && bounds.outHeight / (sample * 2) >= maxDim) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
