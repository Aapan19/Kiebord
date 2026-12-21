package com.codepotro.borno.feature.ime.clipboard

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** A bottom card that explains why photo access is needed, then asks for it. */
class ClipboardPermissionActivity : Activity() {

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ScreenshotWatcher.hasImageAccess(this)) {
            startWatching()
            finish()
            return
        }
        ScreenshotWatcher.markAsked(this)
        setContentView(buildContent())
    }

    private fun buildContent(): View {
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val cardColor = if (dark) Color.parseColor("#1F2330") else Color.WHITE
        val titleColor = if (dark) Color.WHITE else Color.parseColor("#101828")
        val bodyColor = if (dark) Color.parseColor("#B8C0D4") else Color.parseColor("#475467")
        val accent = Color.parseColor("#4F7CFF")
        val chipColor = if (dark) Color.parseColor("#2A3042") else Color.parseColor("#EEF3FF")

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#99000000"))
            setOnClickListener { finish() }
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardColor, 28)
            setPadding(dp(24), dp(14), dp(24), dp(20))
            isClickable = true
        }

        // Drag-handle style pill
        card.addView(View(this).apply { background = rounded(bodyColor and 0x55FFFFFF or 0x33000000, 3) },
            LinearLayout.LayoutParams(dp(40), dp(5)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(18)
            })

        card.addView(TextView(this).apply {
            text = "\uD83D\uDCF8"
            textSize = 30f
            gravity = Gravity.CENTER
            background = rounded(chipColor, 20)
        }, LinearLayout.LayoutParams(dp(64), dp(64)).apply { bottomMargin = dp(16) })

        card.addView(TextView(this).apply {
            text = "স্ক্রিনশট পেস্ট চালু করুন"
            setTextColor(titleColor)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
        })
        card.addView(TextView(this).apply {
            text = "স্ক্রিনশট নিলেই কিবোর্ডে পেস্ট করার অপশন আসবে, জিবোর্ডের মতো।"
            setTextColor(bodyColor)
            textSize = 15f
            setLineSpacing(0f, 1.15f)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6)
            bottomMargin = dp(16)
        })

        listOf(
            "শুধু স্ক্রিনশট ক্লিপবোর্ডে রাখা হয়",
            "ছবি ফোনেই থাকে, কোথাও পাঠানো হয় না",
            "পরে ক্লিপবোর্ড সেটিংস থেকে অটো-ডিলিট বদলানো যায়"
        ).forEach { line ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(TextView(this).apply {
                text = "✓"
                setTextColor(Color.WHITE)
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = rounded(accent, 12)
            }, LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(12) })
            row.addView(TextView(this).apply {
                text = line
                setTextColor(titleColor)
                textSize = 14.5f
            })
            card.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })
        }

        card.addView(TextView(this).apply {
            text = "পরের ধাপে \"Allow\" বেছে নিন।"
            setTextColor(bodyColor)
            textSize = 13f
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6)
            bottomMargin = dp(18)
        })

        card.addView(TextView(this).apply {
            text = "চালু করুন"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(accent, 26)
            setOnClickListener {
                requestPermissions(ScreenshotWatcher.requiredPermissions(), REQUEST_CODE)
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)))

        card.addView(TextView(this).apply {
            text = "এখন নয়"
            setTextColor(bodyColor)
            textSize = 15f
            gravity = Gravity.CENTER
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { topMargin = dp(4) })

        root.addView(card, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM
        ).apply { setMargins(dp(12), dp(12), dp(12), dp(16)) })

        card.translationY = dp(60).toFloat()
        card.alpha = 0f
        card.animate().translationY(0f).alpha(1f).setDuration(260).start()
        return root
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (ScreenshotWatcher.hasImageAccess(this)) {
            startWatching()
            Toast.makeText(this, "স্ক্রিনশট পেস্ট চালু হয়েছে", Toast.LENGTH_SHORT).show()
        } else {
            val blocked = permissions.any { !shouldShowRequestPermissionRationale(it) }
            if (blocked) {
                Toast.makeText(this, "সেটিংস থেকে ছবির অনুমতি দিন", Toast.LENGTH_LONG).show()
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                    )
                }
            }
        }
        finish()
    }

    private fun startWatching() {
        SandboxedClipboardManager.getInstance(applicationContext).screenshotWatcher()?.start()
    }

    private companion object {
        const val REQUEST_CODE = 4107
    }
}
