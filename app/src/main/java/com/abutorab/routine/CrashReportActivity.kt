package com.abutorab.routine

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class CrashReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashReport = CrashReporter.readReport(this)
        val nonFatalLog = CrashReporter.readNonFatalLog(this)
        val fullReport = buildString {
            if (crashReport.isNotBlank()) {
                append(crashReport.trimEnd())
            } else {
                append("No crash report found.")
            }
            if (nonFatalLog.isNotBlank()) {
                append("\n\n--- Recent Non-Fatal Errors ---\n")
                append(nonFatalLog.trimEnd())
            }
        }

        val pad16 = dp(16)
        val pad12 = dp(12)
        val pad8 = dp(8)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(pad16, pad16, pad16, pad16)
            setOnApplyWindowInsetsListener { view, insets ->
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    val bars = insets.getInsets(WindowInsets.Type.systemBars())
                    view.setPadding(
                        bars.left + pad16,
                        bars.top + pad16,
                        bars.right + pad16,
                        bars.bottom + pad16
                    )
                } else {
                    @Suppress("DEPRECATION")
                    view.setPadding(
                        insets.systemWindowInsetLeft + pad16,
                        insets.systemWindowInsetTop + pad16,
                        insets.systemWindowInsetRight + pad16,
                        insets.systemWindowInsetBottom + pad16
                    )
                }
                insets
            }
        }

        val titleView = TextView(this).apply {
            text = "Something went wrong"
            setTextColor(Color.parseColor("#18212B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(4))
        }
        root.addView(titleView)

        val subtitleView = TextView(this).apply {
            text = "Copy or share this report so the issue can be fixed, then tap Continue."
            setTextColor(Color.parseColor("#5A6776"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, 0, 0, pad12)
        }
        root.addView(subtitleView)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F5F7FA"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val reportView = TextView(this).apply {
            text = fullReport
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#18212B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextIsSelectable(true)
            setPadding(pad12, pad12, pad12, pad12)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scrollView.addView(reportView)
        root.addView(scrollView)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, pad12, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val copyButton = Button(this).apply {
            text = "Copy"
            minimumHeight = dp(48)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = pad8
            }
            setOnClickListener {
                copyReport(fullReport)
            }
        }

        val shareButton = Button(this).apply {
            text = "Share"
            minimumHeight = dp(48)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = pad8
            }
            setOnClickListener {
                shareReport(fullReport)
            }
        }

        val continueButton = Button(this).apply {
            text = "Continue"
            minimumHeight = dp(48)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                CrashReporter.clear(this@CrashReportActivity)
                val mainIntent = Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(mainIntent)
                finish()
            }
        }

        buttonRow.addView(copyButton)
        buttonRow.addView(shareButton)
        buttonRow.addView(continueButton)
        root.addView(buttonRow)

        setContentView(root)
    }

    private fun copyReport(report: String) {
        runCatching {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Crash Report", report))
            Toast.makeText(this, "Crash report copied", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareReport(report: String) {
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Abutorab Routine Crash Report")
                putExtra(Intent.EXTRA_TEXT, report)
            }
            startActivity(Intent.createChooser(shareIntent, "Share crash report"))
        }.onFailure {
            Toast.makeText(this, "Could not share report", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}
