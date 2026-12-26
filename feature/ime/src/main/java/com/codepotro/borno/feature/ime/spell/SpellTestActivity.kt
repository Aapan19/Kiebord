package com.codepotro.borno.feature.ime.spell

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SpellCheckerSession
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import android.view.textservice.TextServicesManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Shows, for the typed words, what KieBoard+'s spelling rules say and what Android's spell checker
 * service actually answers, to find where a missing red underline gets lost.
 */
class SpellTestActivity : Activity(), SpellCheckerSession.SpellCheckerSessionListener {

    private lateinit var input: EditText
    private lateinit var ownReport: TextView
    private lateinit var systemReport: TextView
    private var session: SpellCheckerSession? = null
    private var rules: SpellRules? = null
    private var checkedText = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "বানান পরীক্ষা"
        val pad = (16 * resources.displayMetrics.density).toInt()

        input = EditText(this).apply { setText("ব্যাথা পাখী চাডে ডেখা কলশি মিনিয়ে ব্যাবহার শুন্য") }
        val run = Button(this).apply {
            text = "পরীক্ষা করুন"
            isAllCaps = false
            setOnClickListener { runTest() }
        }
        val copy = Button(this).apply {
            text = "ফলাফল কপি করুন"
            isAllCaps = false
            setOnClickListener {
                val report = "${ownReport.text}\n\n${systemReport.text}"
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("spell test", report))
            }
        }
        ownReport = TextView(this).apply { setTextIsSelectable(true) }
        systemReport = TextView(this).apply { setTextIsSelectable(true) }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            fitsSystemWindows = true
            listOf(input, run, ownReport, systemReport, copy).forEach { addView(it) }
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(column)
        })
    }

    private fun words(): List<String> = checkedText.split(Regex("\\s+")).filter { it.isNotBlank() }

    private fun runTest() {
        checkedText = input.text.toString()
        ownReport.text = "শব্দভান্ডার লোড হচ্ছে..."
        systemReport.text = "Android-এর উত্তরের অপেক্ষা..."
        val words = words()
        Thread {
            val loaded = rules ?: SpellRulesLoader.load(applicationContext)
            val report = if (loaded == null) {
                "শব্দভান্ডার লোড হয়নি"
            } else {
                words.joinToString("\n") { "$it → ${loaded.explain(it)}" }
            }
            runOnUiThread {
                rules = loaded
                ownReport.text = "১. আমাদের নিয়ম:\n$report"
            }
        }.start()
        askAndroid()
    }

    private fun askAndroid() {
        val manager = getSystemService(Context.TEXT_SERVICES_MANAGER_SERVICE) as TextServicesManager
        val state = StringBuilder("২. Android-এর অবস্থা:\n")
        state.append("ডিভাইস: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n")
        state.append("বাছাই করা চেকার: ")
        // Hidden setting: newer Android versions refuse to let apps read it.
        state.append(runCatching { Settings.Secure.getString(contentResolver, "selected_spell_checker") }.getOrNull() ?: "জানা যায়নি")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            state.append("\nচালু আছে: ${manager.isSpellCheckerEnabled}")
            state.append("\nচলতি চেকার: ${manager.currentSpellCheckerInfo?.packageName}")
        }
        session?.close()
        session = manager.newSpellCheckerSession(null, null, this, true)
        if (session == null) state.append("\nসেশন খোলা যায়নি")
        systemReport.text = state
        session?.getSentenceSuggestions(arrayOf(TextInfo(checkedText)), 5)
    }

    override fun onGetSuggestions(results: Array<out SuggestionsInfo>?) = Unit

    override fun onGetSentenceSuggestions(results: Array<out SentenceSuggestionsInfo>?) {
        val lines = StringBuilder("\n\nAndroid যা ফেরত দিল:")
        results?.filterNotNull()?.forEach { sentence ->
            for (i in 0 until sentence.suggestionsCount) {
                val start = sentence.getOffsetAt(i)
                val end = start + sentence.getLengthAt(i)
                if (start < 0 || end > checkedText.length) continue
                val info = sentence.getSuggestionsInfoAt(i)
                val first = (0 until info.suggestionsCount.coerceAtLeast(0))
                    .take(3).joinToString(", ") { info.getSuggestionAt(it) }
                lines.append("\n${checkedText.substring(start, end)} → ${info.suggestionsAttributes} $first")
            }
        } ?: lines.append(" কিছু না")
        systemReport.append(lines)
    }

    override fun onDestroy() {
        session?.close()
        super.onDestroy()
    }
}
