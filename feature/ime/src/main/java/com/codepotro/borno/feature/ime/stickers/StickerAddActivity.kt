package com.codepotro.borno.feature.ime.stickers

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import com.codepotro.borno.data.sticker.StickerStore

/**
 * Lets the user pick GIFs and pictures and copies them into a pack. Started from the keyboard, which
 * cannot open the system file picker itself. No storage permission is needed.
 */
class StickerAddActivity : Activity() {

    private var pack: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pack = savedInstanceState?.getString(EXTRA_PACK) ?: intent.getStringExtra(EXTRA_PACK)
        // The file picker is already open; remember that through any further recreation.
        if (savedInstanceState?.getBoolean(STATE_PICKING) == true) {
            picking = true
            return
        }
        if (pack == null) askPackName() else pickFiles()
    }

    private var picking = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXTRA_PACK, pack)
        outState.putBoolean(STATE_PICKING, picking)
    }

    private fun askPackName() {
        val field = EditText(this).apply {
            hint = "Pack name"
            isSingleLine = true
            filters = arrayOf(InputFilter.LengthFilter(24))
        }
        val margin = (20 * resources.displayMetrics.density).toInt()
        val holder = FrameLayout(this).apply {
            setPadding(margin, 0, margin, 0)
            addView(field)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("New sticker pack")
            .setView(holder)
            .setPositiveButton("Create") { _, _ ->
                val name = StickerStore.getInstance(this).createPack(field.text.toString())
                if (name == null) {
                    finish()
                } else {
                    pack = name
                    pickFiles()
                }
            }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun pickFiles() {
        picking = true
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/gif", "image/png", "image/webp", "image/jpeg"))
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        try {
            startActivityForResult(intent, REQUEST_PICK)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No file picker found", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PICK) return
        val uris = mutableListOf<Uri>()
        if (resultCode == RESULT_OK && data != null) {
            val clip = data.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
            } else {
                data.data?.let { uris.add(it) }
            }
        }
        val target = pack
        if (uris.isEmpty() || target == null) {
            finish()
            return
        }
        val store = StickerStore.getInstance(this)
        Thread {
            val added = uris.count { uri ->
                runCatching { contentResolver.openInputStream(uri)?.use { store.add(target, it) } }
                    .getOrNull() != null
            }
            runOnUiThread {
                val skipped = uris.size - added
                val message = "Added $added to $target" +
                    if (skipped > 0) " ($skipped skipped: not a picture or over 8 MB)" else ""
                Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
                finish()
            }
        }.start()
    }

    companion object {
        const val EXTRA_PACK = "pack"
        private const val STATE_PICKING = "picking"
        private const val REQUEST_PICK = 4201
    }
}
