package com.example.qubitapp

import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {
    private val green = Color.rgb(33, 78, 61)
    private val cream = Color.rgb(238, 241, 230)
    private lateinit var content: LinearLayout
    private var screen = "login"
    private var email = ""
    private val prefs by lazy { getSharedPreferences("qubit_settings", MODE_PRIVATE) }
    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        email = savedInstanceState?.getString("email") ?: ""
        when (savedInstanceState?.getString("screen")) {
            "dashboard" -> dashboard()
            "settings" -> settings()
            else -> login()
        }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen)
        outState.putString("email", email)
        super.onSaveInstanceState(outState)
    }
    private fun rounded(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(16).toFloat() }
    private fun page(name: String, heading: String) {
        screen = name
        val scroll = ScrollView(this).apply { setBackgroundColor(cream); isFillViewport = true }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(24), dp(24), dp(24)) }
        scroll.addView(content)
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); insets
        }
        ViewCompat.requestApplyInsets(scroll)
        label("Qubit", 32, true)
        label(heading, 24, true)
    }
    private fun add(view: View) {
        content.addView(view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
    }
    private fun label(value: String, size: Int = 16, bold: Boolean = false) {
        add(TextView(this).apply { text = value; textSize = size.toFloat(); setTextColor(green); if (bold) setTypeface(null, Typeface.BOLD) })
    }
    private fun button(value: String, action: () -> Unit) {
        add(Button(this).apply { text = value; isAllCaps = false; backgroundTintList = android.content.res.ColorStateList.valueOf(green); setTextColor(Color.WHITE); minHeight = dp(48); setOnClickListener { action() } })
    }
    private fun field(hintText: String, type: Int): EditText = EditText(this).apply {
        hint = hintText; inputType = type; setSingleLine(true); setTextColor(green); setHintTextColor(Color.DKGRAY); background = rounded(Color.WHITE); setPadding(dp(16), dp(14), dp(16), dp(14)); add(this)
    }
    private fun login() {
        page("login", "Welcome back")
        label("Sign in to your demo account")
        val user = field("Email", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val pass = field("Password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        button("Log in") {
            val entered = user.text.toString().trim()
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(entered).matches()) user.error = "Enter a valid email"
            else if (pass.text.isBlank()) pass.error = "Enter a password"
            else { email = entered; dashboard() }
        }
        label("Demo only: no real authentication. Use a sample password.")
    }
    private fun dashboard() {
        page("dashboard", "Dashboard")
        label("Sample financial data")
        add(TextView(this).apply { text = "Total balance\n\$1,250.00"; textSize = 26f; setTextColor(Color.WHITE); background = rounded(green); setPadding(dp(20), dp(24), dp(20), dp(24)) })
        label("Monthly budget", 20, true)
        label("\$600 of \$1,000 spent")
        add(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = 60; progressTintList = android.content.res.ColorStateList.valueOf(green) })
        label("Recent transactions", 20, true)
        label("Food                         −\$25.00")
        label("Shopping                 −\$50.00")
        button("Settings") { settings() }
    }
    private fun settings() {
        page("settings", "Settings")
        label("Account", 20, true)
        label(email)
        add(Switch(this).apply { text = "Notifications (preference only)"; setTextColor(green); isChecked = prefs.getBoolean("notifications", true); setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("notifications", checked).apply() } })
        label("Currency: USD")
        button("Dashboard") { dashboard() }
        button("Log out") { email = ""; login() }
    }
    @Deprecated("Legacy back navigation")
    override fun onBackPressed() {
        when (screen) { "settings" -> dashboard(); "dashboard" -> { email = ""; login() }; else -> super.onBackPressed() }
    }
}
