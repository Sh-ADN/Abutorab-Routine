package com.abutorab.routine

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/** Runs in its own process (":crashlog") so it still opens when the main process crashes at start-up. */
class CrashLogActivity : Activity() {

    private lateinit var body: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3, pad, pad)
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        val title = TextView(this).apply {
            text = "Routine crash log"
            textSize = 20f
            setTextColor(0xFF111111.toInt())
        }
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val copy = Button(this).apply { text = "Copy"; setOnClickListener { copyText() } }
        val share = Button(this).apply { text = "Share"; setOnClickListener { shareText() } }
        val clear = Button(this).apply {
            text = "Clear"
            setOnClickListener { clearFiles(); body.text = load() }
        }
        buttons.addView(copy)
        buttons.addView(share)
        buttons.addView(clear)

        body = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setTextColor(0xFF111111.toInt())
            setTextIsSelectable(true)
            text = load()
        }
        val scroll = ScrollView(this).apply { addView(body) }

        root.addView(title)
        root.addView(buttons)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        setContentView(root)
    }

    private fun readFile(name: String): String = try {
        val file = File(filesDir, name)
        if (file.exists()) file.readText() else ""
    } catch (t: Throwable) {
        "(could not read $name: $t)"
    }

    private fun load(): String {
        val crash = readFile("last_crash.txt")
        val nonFatal = readFile("non_fatal.txt")
        return buildString {
            append("=== LAST CRASH ===\n")
            append(if (crash.isBlank()) "(none recorded)\n" else crash)
            append("\n=== NON-FATAL LOG ===\n")
            append(if (nonFatal.isBlank()) "(none)\n" else nonFatal)
        }
    }

    private fun copyText() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("crash log", body.text))
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    }

    private fun shareText() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body.text.toString())
        }
        startActivity(Intent.createChooser(intent, "Share crash log"))
    }

    private fun clearFiles() {
        File(filesDir, "last_crash.txt").delete()
        File(filesDir, "non_fatal.txt").delete()
    }
}
