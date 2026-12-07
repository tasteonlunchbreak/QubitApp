package com.example.qubitapp

import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.res.ColorStateList
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.app.DatePickerDialog
import org.json.JSONArray
import org.json.JSONObject
import android.app.AlertDialog

class MainActivity : AppCompatActivity() {
    private val green = Color.rgb(33, 78, 61)
    private val cream = Color.rgb(238, 241, 230)
    private val grey = Color.rgb(112, 120, 110)
    private val sage = Color.rgb(232, 238, 221)
    private val tagColor = Color.rgb(242, 244, 237)
    private val red = Color.rgb(190, 50, 45)
    private val redTint = Color.rgb(250, 226, 222)

    private lateinit var content: LinearLayout
    private var screen = "login"
    private var email = ""

    // Filters (Transactions screen)
    private var typeFilter = "all"
    private var searchQuery = ""
    private var categoryFilter = "All categories"
    private var monthFilter = "All months"

    // Data
    private val transactionList = mutableListOf<Transaction>()
    private val categoryList = mutableListOf<String>()
    private val categoryLimits = mutableMapOf<String, Double>()
    private var monthlyBudget = 0.0

    // Profile (Settings)
    private var username = ""
    private var displayName = ""
    private var passwordHash = ""
    private var primaryLabel = "Home"
    private val phones = mutableListOf<Contact>()
    private val extraEmails = mutableListOf<Contact>()
    private val subscriptions = mutableMapOf<String, MutableSet<String>>()
    private val subscriptionTopics = listOf("Monthly summary", "Budget alerts", "Tips and product news")

    private val defaultCategories = listOf("Food", "Groceries", "Rent", "Utilities", "Entertainment", "Transportation", "Paycheck", "Other")
    private val monthOrder = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    private val prefs by lazy { getSharedPreferences("qubit_settings", MODE_PRIVATE) }
    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        email = savedInstanceState?.getString("email") ?: ""
        when (savedInstanceState?.getString("screen")) {
            "dashboard" -> dashboard()
            "settings" -> settings()
            "transactions" -> transactions()
            "budget" -> budget()
            "insights" -> insights()
            "categories" -> categoriesScreen()
            "add" -> addTransaction()
            else -> login()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen)
        outState.putString("email", email)
        super.onSaveInstanceState(outState)
    }

    private fun rounded(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(16).toFloat() }

    private val navScreens = setOf("dashboard", "transactions", "budget", "insights", "settings", "categories")

    private fun page(name: String, heading: String) {
        screen = name

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(cream) }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(24), dp(24), dp(24)) }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        if (name in navScreens) {
            root.addView(View(this).apply { setBackgroundColor(Color.rgb(220, 224, 212)) }, LinearLayout.LayoutParams(-1, dp(1)))
            root.addView(bottomNav(name), LinearLayout.LayoutParams(-1, -2))
        }

        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); insets
        }
        ViewCompat.requestApplyInsets(root)

        label("Qubit", 32, true)
        label(heading, 24, true)
    }

    private fun bottomNav(current: String): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.WHITE)
            setPadding(0, dp(8), 0, dp(8))
        }
        // Swap these for Vector Asset icons if you like (ic_home, ic_receipt_long, ic_pie_chart, ic_insights, ic_settings)
        val items = listOf(
            Triple("dashboard", "Home", android.R.drawable.ic_menu_compass),
            Triple("transactions", "Activity", android.R.drawable.ic_menu_recent_history),
            Triple("budget", "Budget", android.R.drawable.ic_menu_agenda),
            Triple("insights", "Insights", android.R.drawable.ic_menu_info_details),
            Triple("settings", "Settings", android.R.drawable.ic_menu_manage)
        )
        val highlight = if (current == "categories") "settings" else current
        items.forEach { (key, title, icon) ->
            val tint = if (key == highlight) green else grey
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setOnClickListener {
                    if (key == current) return@setOnClickListener
                    when (key) {
                        "dashboard" -> dashboard()
                        "transactions" -> transactions()
                        "budget" -> budget()
                        "insights" -> insights()
                        "settings" -> settings()
                    }
                }
            }
            item.addView(ImageView(this).apply { setImageResource(icon); setColorFilter(tint) }, LinearLayout.LayoutParams(dp(24), dp(24)))
            item.addView(TextView(this).apply {
                text = title; textSize = 11f; setTextColor(tint)
                if (key == highlight) setTypeface(null, Typeface.BOLD)
            }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) })
            bar.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return bar
    }

    private fun add(view: View) {
        content.addView(view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
    }

    private fun label(value: String, size: Int = 16, bold: Boolean = false) {
        add(TextView(this).apply { text = value; textSize = size.toFloat(); setTextColor(green); if (bold) setTypeface(null, Typeface.BOLD) })
    }

    private fun button(value: String, action: () -> Unit) {
        add(Button(this).apply { text = value; isAllCaps = false; backgroundTintList = ColorStateList.valueOf(green); setTextColor(Color.WHITE); minHeight = dp(48); setOnClickListener { action() } })
    }

    private fun smallButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value; isAllCaps = false; setOnClickListener { action() }
    }

    private fun field(hintText: String, type: Int): EditText = EditText(this).apply {
        hint = hintText; setSingleLine(true); inputType = type; setTextColor(green); setHintTextColor(Color.DKGRAY); background = rounded(Color.WHITE); setPadding(dp(16), dp(14), dp(16), dp(14)); add(this)
    }

    private fun banner(message: String) {
        add(TextView(this).apply {
            text = message; textSize = 14f; setTextColor(red); setTypeface(null, Typeface.BOLD)
            background = rounded(redTint); setPadding(dp(14), dp(10), dp(14), dp(10))
        })
    }

    private fun progressBar(percent: Int, color: Int = green) {
        add(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = percent.coerceIn(0, 100); progressTintList = ColorStateList.valueOf(color)
        })
    }

    private fun insightCard(head: String, body: String) {
        add(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            addView(TextView(this@MainActivity).apply { text = head; textSize = 13f; setTextColor(grey) })
            addView(TextView(this@MainActivity).apply { text = body; textSize = 16f; setTextColor(green) })
        })
    }

    /** Turns a field red; it goes back to normal as soon as the user types. */
    private fun markInvalid(et: EditText, message: String? = null) {
        et.background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(16).toFloat(); setStroke(dp(2), red) }
        et.setTextColor(red)
        if (message != null) et.error = message
        var reset = false
        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!reset) { reset = true; et.background = rounded(Color.WHITE); et.setTextColor(green) }
            }
        })
    }

    /** Returns a positive amount, or null for text, negatives, zero, etc. */
    private fun parseAmount(text: String): Double? {
        val clean = text.trim()
        if (!Regex("^(\\d+\\.?\\d*|\\.\\d+)$").matches(clean)) return null
        val v = clean.toDoubleOrNull() ?: return null
        return if (v <= 0) null else v
    }

    private fun showMissing(missing: List<String>) {
        AlertDialog.Builder(this)
            .setTitle("Missing information")
            .setMessage("Please fill out the required fields:\n\n" + missing.joinToString("\n") { "• $it" })
            .setPositiveButton("OK", null)
            .show()
    }

    private fun loadData() { loadTransactions(); loadCategories(); loadBudget() }
    private fun saveAll() { saveTransactions(); saveCategories(); saveBudget() }

    private fun formatMoney(amount: Double): String {
        val sign = if (amount < 0) "-" else ""
        return sign + "\$" + "%,.2f".format(kotlin.math.abs(amount))
    }

    private fun saveTransactions() {
        val array = JSONArray()
        transactionList.forEach { t ->
            val obj = JSONObject()
            obj.put("amount", t.amount)
            obj.put("merchant", t.merchant)
            obj.put("isIncome", t.isIncome)
            obj.put("category", t.category)
            obj.put("date", t.date)
            array.put(obj)
        }
        prefs.edit().putString("transactions_$email", array.toString()).apply()
    }

    private fun loadTransactions() {
        transactionList.clear()
        val saved = prefs.getString("transactions_$email", null) ?: return
        val array = JSONArray(saved)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            transactionList.add(
                Transaction(
                    amount = obj.getDouble("amount"),
                    merchant = obj.getString("merchant"),
                    isIncome = obj.getBoolean("isIncome"),
                    category = obj.getString("category"),
                    date = obj.getString("date"),
                )
            )
        }
    }

    private fun saveCategories() {
        val array = JSONArray()
        categoryList.forEach { array.put(it) }
        prefs.edit().putString("categories_$email", array.toString()).apply()
    }

    private fun loadCategories() {
        categoryList.clear()
        val saved = prefs.getString("categories_$email", null)
        if (saved == null) {
            categoryList.addAll(defaultCategories)
        } else {
            val array = JSONArray(saved)
            for (i in 0 until array.length()) categoryList.add(array.getString(i))
        }
        if ("Other" !in categoryList) categoryList.add("Other")
    }

    private fun saveBudget() {
        val limits = JSONObject()
        categoryLimits.forEach { (c, v) -> limits.put(c, v) }
        prefs.edit()
            .putString("budget_$email", monthlyBudget.toString())
            .putString("limits_$email", limits.toString())
            .apply()
    }

    private fun loadBudget() {
        monthlyBudget = prefs.getString("budget_$email", null)?.toDoubleOrNull() ?: 0.0
        categoryLimits.clear()
        val saved = prefs.getString("limits_$email", null) ?: return
        val obj = JSONObject(saved)
        obj.keys().forEach { key -> categoryLimits[key] = obj.getDouble(key) }
    }

    private fun currentMonth(): String = java.text.SimpleDateFormat("MMM", java.util.Locale.US).format(java.util.Date())

    private fun monthSpent(): Double =
        transactionList.filter { !it.isIncome && it.date.startsWith(currentMonth()) }.sumOf { it.amount }

    private fun spentIn(category: String): Double =
        transactionList.filter { !it.isIncome && it.category == category && it.date.startsWith(currentMonth()) }.sumOf { it.amount }

    private fun overLimitCategories(): List<String> =
        categoryLimits.filter { (c, limit) -> spentIn(c) > limit }.keys.toList()

    /** Overspending detection, run after an expense is saved. */
    private fun overspendingMessages(t: Transaction): List<String> {
        val msgs = mutableListOf<String>()
        if (t.isIncome || !t.date.startsWith(currentMonth())) return msgs
        val spent = monthSpent()
        if (monthlyBudget > 0 && spent > monthlyBudget) {
            msgs.add("You've spent ${formatMoney(spent)} this month, which is ${formatMoney(spent - monthlyBudget)} over your ${formatMoney(monthlyBudget)} monthly budget.\n\nCategory flagged: ${t.category}")
        }
        val limit = categoryLimits[t.category]
        if (limit != null && spentIn(t.category) > limit) {
            msgs.add("${t.category} is over its limit: ${formatMoney(spentIn(t.category))} spent of ${formatMoney(limit)}.")
        }
        return msgs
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
            else {
                val typed = pass.text.toString().trim()
                email = entered
                loadProfile()
                if (passwordHash.isBlank()) {
                    if (typed.length < 6) {
                        email = ""
                        pass.error = "Use at least 6 characters to set your password"
                    } else {
                        passwordHash = sha256(typed)
                        saveProfile()
                        dashboard()
                    }
                } else if (passwordHash == sha256(typed)) {
                    dashboard()
                } else {
                    email = ""
                    pass.error = "Incorrect password"
                }
            }
        }
        label("Demo only: the first time you log in, your password is saved to your profile. You can change it in Settings.")
    }

    private fun dashboard() {
        page("dashboard", "Dashboard")
        loadData()
        val moneyIn = transactionList.filter { it.isIncome }.sumOf { it.amount }
        val moneyOut = transactionList.filter { !it.isIncome }.sumOf { it.amount }
        val balance = moneyIn - moneyOut

        label("Financial summary")
        add(TextView(this).apply { text = "Remaining balance\n" + formatMoney(balance); textSize = 26f; setTextColor(Color.WHITE); background = rounded(green); setPadding(dp(20), dp(24), dp(20), dp(24)) })
        sideBySide(summaryCard("Total income", formatMoney(moneyIn)), summaryCard("Total expenses", formatMoney(moneyOut)))

        label("Monthly budget", 20, true)
        if (monthlyBudget > 0) {
            val spent = monthSpent()
            label("${formatMoney(spent)} of ${formatMoney(monthlyBudget)} spent this month")
            label("Remaining: ${formatMoney(monthlyBudget - spent)}")
            progressBar((spent / monthlyBudget * 100).toInt(), if (spent > monthlyBudget) red else green)
            if (spent > monthlyBudget) banner("Overspending: ${formatMoney(spent - monthlyBudget)} over budget this month")
        } else {
            label("No budget set yet. Create one in the Budget tab.")
        }
        val over = overLimitCategories()
        if (over.isNotEmpty()) banner("Over category limit: " + over.joinToString(", "))

        label("Recent transactions", 20, true)
        if (transactionList.isEmpty()) {
            label("No transactions yet")
        } else {
            transactionList.take(3).forEach { t ->
                val sign = if (t.isIncome) "+" else "-"
                val name = if (t.merchant.isBlank()) t.category else t.merchant
                label("$sign${formatMoney(t.amount)}  $name · ${t.date}")
            }
        }
        button("+ Add transaction") { addTransaction() }
    }

    private val accountKeys = listOf("transactions_", "categories_", "budget_", "limits_", "profile_")

    private fun accountDataExists(e: String) = accountKeys.any { prefs.contains(it + e) }

    private fun moveAccountData(old: String, new: String) {
        val edit = prefs.edit()
        accountKeys.forEach { p ->
            prefs.getString(p + old, null)?.let { edit.putString(p + new, it).remove(p + old) }
        }
        edit.apply()
    }

    private fun loadProfile() {
        username = email.substringBefore("@"); displayName = ""; passwordHash = ""; primaryLabel = "Home"
        phones.clear(); extraEmails.clear(); subscriptions.clear()
        val saved = prefs.getString("profile_$email", null) ?: return
        val o = JSONObject(saved)
        username = o.optString("username").ifBlank { email.substringBefore("@") }
        displayName = o.optString("name")
        passwordHash = o.optString("password")
        primaryLabel = o.optString("primaryLabel", "Home")
        o.optJSONArray("phones")?.let { a ->
            for (i in 0 until a.length()) { val c = a.getJSONObject(i); phones.add(Contact(c.getString("value"), c.getString("label"))) }
        }
        o.optJSONArray("emails")?.let { a ->
            for (i in 0 until a.length()) { val c = a.getJSONObject(i); extraEmails.add(Contact(c.getString("value"), c.getString("label"))) }
        }
        o.optJSONObject("subs")?.let { subs ->
            subs.keys().forEach { k ->
                val arr = subs.getJSONArray(k)
                val set = mutableSetOf<String>()
                for (i in 0 until arr.length()) set.add(arr.getString(i))
                subscriptions[k] = set
            }
        }
    }

    private fun saveProfile() {
        val o = JSONObject()
        o.put("username", username)
        o.put("name", displayName)
        o.put("password", passwordHash)
        o.put("primaryLabel", primaryLabel)
        val p = JSONArray()
        phones.forEach { p.put(JSONObject().put("value", it.value).put("label", it.label)) }
        o.put("phones", p)
        val e = JSONArray()
        extraEmails.forEach { e.put(JSONObject().put("value", it.value).put("label", it.label)) }
        o.put("emails", e)
        val subs = JSONObject()
        subscriptions.forEach { (addr, topics) -> subs.put(addr, JSONArray(topics.toList())) }
        o.put("subs", subs)
        prefs.edit().putString("profile_$email", o.toString()).apply()
    }

    private fun sha256(text: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun validPhone(text: String) =
        Regex("^[+()\\-\\s\\d]+$").matches(text) && text.count { it.isDigit() } in 7..15

    private fun divider(): View = View(this).apply { setBackgroundColor(Color.rgb(228, 230, 220)) }

    private fun pillButton(text: String, onClick: () -> Unit) = TextView(this).apply {
        this.text = text; textSize = 12f; setTextColor(green)
        background = GradientDrawable().apply { setColor(sage); cornerRadius = dp(8).toFloat() }
        setPadding(dp(12), dp(6), dp(12), dp(6))
        setOnClickListener { onClick() }
    }

    private fun sectionTitle(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply { this.text = text; textSize = 12f; setTextColor(grey); setTypeface(null, Typeface.BOLD) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14); bottomMargin = dp(6) })
        parent.addView(divider(), LinearLayout.LayoutParams(-1, dp(1)))
    }

    private fun profileRow(
        parent: LinearLayout,
        primary: String,
        secondary: String?,
        dimmed: Boolean,
        buttonText: String,
        onButton: () -> Unit,
        onTap: (() -> Unit)? = null
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(12))
            if (onTap != null) setOnClickListener { onTap() }
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(this).apply { text = primary; textSize = 16f; setTextColor(if (dimmed) grey else green) })
        if (secondary != null) texts.addView(TextView(this).apply { text = secondary; textSize = 12f; setTextColor(grey) })
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(pillButton(buttonText, onButton), LinearLayout.LayoutParams(-2, -2))
        parent.addView(row, LinearLayout.LayoutParams(-1, -2))
        parent.addView(divider(), LinearLayout.LayoutParams(-1, dp(1)))
    }

    /** Generic edit dialog. onSave returns an error message to keep the dialog open, or null to close it. */
    private fun showForm(
        title: String,
        hints: List<String>,
        initial: List<String>,
        types: List<Int>,
        deleteLabel: String? = null,
        onDelete: (() -> Unit)? = null,
        onSave: (List<String>) -> String?
    ) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(12), dp(24), 0) }
        val inputs = hints.indices.map { i ->
            EditText(this).apply {
                hint = hints[i]; setSingleLine(true); inputType = types[i]; setText(initial[i])
            }.also { box.addView(it, LinearLayout.LayoutParams(-1, -2)) }
        }
        val error = TextView(this).apply { setTextColor(red); textSize = 13f; visibility = View.GONE }
        box.addView(error, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        val builder = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
        if (deleteLabel != null && onDelete != null) builder.setNeutralButton(deleteLabel) { _, _ -> onDelete() }
        val dialog = builder.create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val message = onSave(inputs.map { it.text.toString().trim() })
            if (message == null) dialog.dismiss() else { error.text = message; error.visibility = View.VISIBLE }
        }
    }

    private fun settings() {
        loadProfile()
        page("settings", (if (displayName.isBlank()) "Your name" else displayName) + "  ✎")
        content.getChildAt(content.childCount - 1).setOnClickListener { editName() }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE)
            setPadding(dp(16), dp(4), dp(16), dp(10))
        }
        add(card)

        sectionTitle(card, "ID")
        profileRow(card, if (username.isBlank()) "Username" else username, null, username.isBlank(), "Change", { editUsername() })

        sectionTitle(card, "Password")
        profileRow(card, if (passwordHash.isBlank()) "Not set" else "***************", null, passwordHash.isBlank(), "Change", { changePassword() })

        sectionTitle(card, "Phone Number")
        phones.forEachIndexed { i, c -> profileRow(card, c.value, c.label, false, "Change", { editPhone(i) }) }
        card.addView(pillButton("Add Another Phone Number") { addPhone() },
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })

        sectionTitle(card, "Email Address")
        profileRow(card, email, primaryLabel, false, "Subscriptions", { subscriptionsDialog(email) }, { editPrimaryEmail() })
        extraEmails.forEachIndexed { i, c ->
            profileRow(card, c.value, c.label, false, "Subscriptions", { subscriptionsDialog(c.value) }, { editEmail(i) })
        }
        card.addView(pillButton("Add Another Email Address") { addEmail() },
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })

        label("Preferences", 20, true)
        add(Switch(this).apply { text = "Notifications (preference only)"; setTextColor(green); isChecked = prefs.getBoolean("notifications", true); setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("notifications", checked).apply() } })
        label("Currency: USD")
        label("Transaction settings", 20, true)
        button("Customize categories") { categoriesScreen() }
        button("Log out") { email = ""; login() }
    }

    private fun editName() {
        showForm("Edit name", listOf("Name"), listOf(displayName),
            listOf(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)) { v ->
            if (v[0].isEmpty()) return@showForm "Enter your name"
            if (v[0].length > 40) return@showForm "Keep it under 40 characters"
            displayName = v[0]; saveProfile(); settings(); null
        }
    }

    private fun editUsername() {
        showForm("Change username", listOf("Username"), listOf(username), listOf(InputType.TYPE_CLASS_TEXT)) { v ->
            if (!Regex("^[A-Za-z0-9._]{3,20}$").matches(v[0])) return@showForm "Use 3-20 letters, numbers, . or _"
            username = v[0]; saveProfile(); settings(); null
        }
    }

    private fun changePassword() {
        val pw = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val needsCurrent = passwordHash.isNotBlank()
        val hints = if (needsCurrent) listOf("Current password", "New password", "Confirm new password")
        else listOf("New password", "Confirm new password")
        showForm("Change password", hints, hints.map { "" }, hints.map { pw }) { v ->
            val offset = if (needsCurrent) 1 else 0
            if (needsCurrent && sha256(v[0]) != passwordHash) return@showForm "Current password is incorrect"
            val newPassword = v[offset]
            if (newPassword.length < 6) return@showForm "Use at least 6 characters"
            if (newPassword != v[offset + 1]) return@showForm "Passwords don't match"
            passwordHash = sha256(newPassword); saveProfile(); settings()
            Toast.makeText(this, "Password updated", Toast.LENGTH_SHORT).show()
            null
        }
    }

    private fun addPhone() {
        showForm("Add phone number", listOf("Phone number", "Label (e.g. Home, Mobile)"), listOf("", ""),
            listOf(InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_TEXT)) { v ->
            if (!validPhone(v[0])) return@showForm "Enter a valid phone number"
            if (phones.any { it.value == v[0] }) return@showForm "That number is already added"
            phones.add(Contact(v[0], v[1].ifBlank { "Other" })); saveProfile(); settings(); null
        }
    }

    private fun editPhone(i: Int) {
        val c = phones[i]
        showForm("Change phone number", listOf("Phone number", "Label (e.g. Home, Mobile)"), listOf(c.value, c.label),
            listOf(InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_TEXT),
            "Delete", { phones.removeAt(i); saveProfile(); settings() }) { v ->
            if (!validPhone(v[0])) return@showForm "Enter a valid phone number"
            if (phones.withIndex().any { it.index != i && it.value.value == v[0] }) return@showForm "That number is already added"
            phones[i] = Contact(v[0], v[1].ifBlank { "Other" }); saveProfile(); settings(); null
        }
    }

    private fun emailInUse(address: String, ignoreExtraIndex: Int = -1): Boolean =
        address.equals(email, ignoreCase = true) ||
                extraEmails.withIndex().any { it.index != ignoreExtraIndex && it.value.value.equals(address, ignoreCase = true) }

    private fun editPrimaryEmail() {
        showForm("Edit email", listOf("Email", "Label (e.g. Home, Work)"), listOf(email, primaryLabel),
            listOf(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_CLASS_TEXT)) { v ->
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(v[0]).matches()) return@showForm "Enter a valid email"
            if (v[0] != email) {
                if (extraEmails.any { it.value.equals(v[0], ignoreCase = true) }) return@showForm "That email is already in your list"
                if (accountDataExists(v[0])) return@showForm "That email already has saved data"
                val old = email
                moveAccountData(old, v[0])
                subscriptions.remove(old)?.let { subscriptions[v[0]] = it }
                email = v[0]
                if (username == old.substringBefore("@")) username = v[0].substringBefore("@")
            }
            primaryLabel = v[1].ifBlank { "Home" }
            saveProfile(); settings(); null
        }
    }

    private fun addEmail() {
        showForm("Add email address", listOf("Email", "Label (e.g. Work)"), listOf("", ""),
            listOf(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_CLASS_TEXT)) { v ->
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(v[0]).matches()) return@showForm "Enter a valid email"
            if (emailInUse(v[0])) return@showForm "That email is already in your list"
            extraEmails.add(Contact(v[0], v[1].ifBlank { "Other" })); saveProfile(); settings(); null
        }
    }

    private fun editEmail(i: Int) {
        val c = extraEmails[i]
        showForm("Edit email address", listOf("Email", "Label (e.g. Work)"), listOf(c.value, c.label),
            listOf(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_CLASS_TEXT),
            "Delete", { subscriptions.remove(c.value); extraEmails.removeAt(i); saveProfile(); settings() }) { v ->
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(v[0]).matches()) return@showForm "Enter a valid email"
            if (emailInUse(v[0], i)) return@showForm "That email is already in your list"
            if (v[0] != c.value) subscriptions.remove(c.value)?.let { subscriptions[v[0]] = it }
            extraEmails[i] = Contact(v[0], v[1].ifBlank { "Other" }); saveProfile(); settings(); null
        }
    }

    private fun subscriptionsDialog(address: String) {
        val current = subscriptions[address] ?: mutableSetOf()
        val checked = BooleanArray(subscriptionTopics.size) { subscriptionTopics[it] in current }
        AlertDialog.Builder(this)
            .setTitle("Subscriptions for $address")
            .setMultiChoiceItems(subscriptionTopics.toTypedArray(), checked) { _, which, isChecked -> checked[which] = isChecked }
            .setPositiveButton("Save") { _, _ ->
                subscriptions[address] = subscriptionTopics.filterIndexed { i, _ -> checked[i] }.toMutableSet()
                saveProfile()
                Toast.makeText(this, "Subscriptions saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun categoriesScreen() {
        page("categories", "Categories")
        loadData()
        label("Add, rename or delete the categories used for transactions and budget limits.", 14)

        categoryList.toList().forEach { c ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(Color.WHITE)
                setPadding(dp(14), dp(6), dp(8), dp(6))
            }
            row.addView(TextView(this).apply { text = c; textSize = 16f; setTextColor(green) }, LinearLayout.LayoutParams(0, -2, 1f))
            if (c != "Other") {
                row.addView(smallButton("Rename") { promptText("Rename category", c) { n -> renameCategory(c, n) } })
                row.addView(smallButton("Delete") {
                    AlertDialog.Builder(this)
                        .setTitle("Delete \"$c\"?")
                        .setMessage("Transactions in this category will be moved to Other.")
                        .setPositiveButton("Delete") { _, _ -> deleteCategory(c) }
                        .setNegativeButton("Cancel", null)
                        .show()
                })
            }
            add(row)
        }

        val newName = field("New category name", InputType.TYPE_CLASS_TEXT)
        button("Add category") {
            val n = newName.text.toString().trim()
            when {
                n.isEmpty() -> markInvalid(newName, "Enter a name")
                categoryList.any { it.equals(n, ignoreCase = true) } -> markInvalid(newName, "That category already exists")
                else -> { categoryList.add(n); saveCategories(); categoriesScreen() }
            }
        }
        button("Back to Settings") { settings() }
    }

    private fun promptText(title: String, initial: String, onOk: (String) -> Unit) {
        val input = EditText(this).apply { setText(initial); setSingleLine(true); setPadding(dp(24), dp(16), dp(24), dp(16)) }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setPositiveButton("Save") { _, _ -> onOk(input.text.toString().trim()) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renameCategory(old: String, new: String) {
        if (new.isEmpty()) { Toast.makeText(this, "Name can't be empty", Toast.LENGTH_SHORT).show(); return }
        if (categoryList.any { it.equals(new, ignoreCase = true) && it != old }) {
            Toast.makeText(this, "That category already exists", Toast.LENGTH_SHORT).show(); return
        }
        val idx = categoryList.indexOf(old)
        if (idx >= 0) categoryList[idx] = new
        for (i in transactionList.indices) {
            if (transactionList[i].category == old) transactionList[i] = transactionList[i].copy(category = new)
        }
        categoryLimits.remove(old)?.let { categoryLimits[new] = it }
        if (categoryFilter == old) categoryFilter = new
        saveAll()
        categoriesScreen()
    }

    private fun deleteCategory(name: String) {
        for (i in transactionList.indices) {
            if (transactionList[i].category == name) transactionList[i] = transactionList[i].copy(category = "Other")
        }
        categoryList.remove(name)
        categoryLimits.remove(name)
        if (categoryFilter == name) categoryFilter = "All categories"
        saveAll()
        categoriesScreen()
    }

    private fun budget() {
        page("budget", "Budget")
        loadData()
        val spent = monthSpent()

        if (monthlyBudget > 0) {
            val remaining = monthlyBudget - spent
            add(TextView(this).apply { text = "Monthly budget\n" + formatMoney(monthlyBudget); textSize = 26f; setTextColor(Color.WHITE); background = rounded(green); setPadding(dp(20), dp(24), dp(20), dp(24)) })
            sideBySide(
                summaryCard("Spent this month", formatMoney(spent)),
                summaryCard("Remaining", formatMoney(remaining), valueColor = if (remaining < 0) red else green)
            )
            progressBar((spent / monthlyBudget * 100).toInt(), if (remaining < 0) red else green)
            if (remaining < 0) banner("Overspending: ${formatMoney(-remaining)} over your monthly budget")
        } else {
            label("No budget yet. Enter a monthly amount to create one.")
        }

        val budgetField = field("Monthly budget, e.g. 1000", InputType.TYPE_CLASS_TEXT)
        if (monthlyBudget > 0) budgetField.setText("%.2f".format(monthlyBudget))
        button(if (monthlyBudget > 0) "Update budget" else "Create budget") {
            val text = budgetField.text.toString().trim()
            if (text.isEmpty()) {
                markInvalid(budgetField)
                showMissing(listOf("Monthly budget amount"))
                return@button
            }
            val value = parseAmount(text)
            if (value == null) {
                markInvalid(budgetField, "Enter a positive number like 1000")
                return@button
            }
            monthlyBudget = value
            saveBudget()
            Toast.makeText(this, "Budget saved", Toast.LENGTH_SHORT).show()
            budget()
        }

        // ----- category limits -----
        label("Category limits", 20, true)
        label("Pick a category and set a monthly limit. Leave the amount blank to remove a limit.", 14)
        val picker = Spinner(this).apply {
            background = rounded(Color.WHITE)
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, categoryList.toList())
        }
        add(picker)
        val limitField = field("Limit, e.g. 200", InputType.TYPE_CLASS_TEXT)
        button("Save limit") {
            val chosen = picker.selectedItem?.toString() ?: return@button
            val text = limitField.text.toString().trim()
            if (text.isEmpty()) {
                categoryLimits.remove(chosen)
            } else {
                val value = parseAmount(text)
                if (value == null) {
                    markInvalid(limitField, "Enter a positive number like 200")
                    return@button
                }
                categoryLimits[chosen] = value
            }
            saveBudget()
            budget()
        }

        if (categoryLimits.isEmpty()) {
            label("No category limits set yet.", 14)
        } else {
            categoryList.filter { it in categoryLimits }.forEach { c ->
                val limit = categoryLimits.getValue(c)
                val used = spentIn(c)
                val over = used > limit
                label("$c: ${formatMoney(used)} of ${formatMoney(limit)}" + if (over) "  ⚠ over limit" else "", 15, over)
                progressBar((used / limit * 100).toInt(), if (over) red else green)
            }
        }
    }

    private fun insights() {
        page("insights", "Spending insights")
        loadData()
        val expenses = transactionList.filter { !it.isIncome }
        val income = transactionList.filter { it.isIncome }.sumOf { it.amount }

        if (expenses.isEmpty()) {
            label("Record some expenses and your insights will show up here.")
            return
        }

        val total = expenses.sumOf { it.amount }
        val byCategory = expenses.groupBy { it.category }
            .map { (c, list) -> c to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
        val top = byCategory.first()
        val largest = expenses.maxByOrNull { it.amount }!!
        val largestName = if (largest.merchant.isBlank()) largest.category else largest.merchant

        insightCard("Top spending category", "${top.first}: ${formatMoney(top.second)} (${"%.0f".format(top.second / total * 100)}% of all spending)")
        insightCard("Largest expense", "${formatMoney(largest.amount)} on $largestName (${largest.date})")
        insightCard("Average expense", "${formatMoney(total / expenses.size)} across ${expenses.size} expense${if (expenses.size == 1) "" else "s"}")

        if (income > 0) {
            val body = if (total > income) "You've spent ${formatMoney(total - income)} more than you've earned."
            else "You've spent ${"%.0f".format(total / income * 100)}% of your income and kept ${formatMoney(income - total)}."
            insightCard("Income vs spending", body)
        }
        if (monthlyBudget > 0) {
            val spent = monthSpent()
            insightCard("This month's budget", "${"%.0f".format(spent / monthlyBudget * 100)}% used (${formatMoney(spent)} of ${formatMoney(monthlyBudget)})")
        }

        label("Spending by category", 20, true)
        byCategory.forEach { (c, amt) ->
            val pct = amt / total * 100
            label("$c  ·  ${"%.0f".format(pct)}%  ·  ${formatMoney(amt)}", 15)
            progressBar(pct.toInt())
        }
    }

    private fun transactions() {
        page("transactions", "Transaction History")
        loadData()
        label("See where it went. Feel good about where you're going.")

        val thisMonth = currentMonth()
        val spentThisMonth = monthSpent()
        val inThisMonth = transactionList.filter { it.isIncome && it.date.startsWith(thisMonth) }.sumOf { it.amount }
        val balance = transactionList.filter { it.isIncome }.sumOf { it.amount } -
                transactionList.filter { !it.isIncome }.sumOf { it.amount }
        sideBySide(summaryCard("Spent this month", formatMoney(spentThisMonth)),
            summaryCard("Money in", formatMoney(inThisMonth)))
        val budgetCard = if (monthlyBudget > 0) {
            val left = monthlyBudget - spentThisMonth
            summaryCard("Budget remaining", formatMoney(left), highlighted = true, valueColor = if (left < 0) red else green, faded = false)
        } else {
            summaryCard("Budget remaining", "Not set", highlighted = true)
        }
        sideBySide(summaryCard("Balance", formatMoney(balance)), budgetCard)
        button("+ Add transaction") { addTransaction() }

        val search = field("Search merchant", InputType.TYPE_CLASS_TEXT)
        search.setText(searchQuery)
        search.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        search.setOnEditorActionListener { _, _, _ ->
            searchQuery = search.text.toString().trim()
            transactions()
            true
        }

        val usedCategories = transactionList.map { it.category }.distinct().sorted()
        val categoryOptions = listOf("All categories") + usedCategories
        val monthOptions = listOf("All months") +
                transactionList.map { it.date.take(3) }.distinct().sortedBy { monthOrder.indexOf(it) }
        if (categoryFilter !in categoryOptions) categoryFilter = "All categories"
        if (monthFilter !in monthOptions) monthFilter = "All months"

        val categoryPicker = Spinner(this).apply {
            background = rounded(Color.WHITE)
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, categoryOptions)
            setSelection(categoryOptions.indexOf(categoryFilter).coerceAtLeast(0))
        }
        categoryPicker.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                val picked = categoryOptions[position]
                if (picked != categoryFilter) { categoryFilter = picked; transactions() }
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }
        add(categoryPicker)

        val monthPicker = Spinner(this).apply {
            background = rounded(Color.WHITE)
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, monthOptions)
            setSelection(monthOptions.indexOf(monthFilter).coerceAtLeast(0))
        }
        monthPicker.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                val picked = monthOptions[position]
                if (picked != monthFilter) { monthFilter = picked; transactions() }
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }
        add(monthPicker)

        fun matchesSearch(t: Transaction): Boolean =
            (categoryFilter == "All categories" || t.category == categoryFilter) &&
                    (monthFilter == "All months" || t.date.startsWith(monthFilter)) &&
                    (searchQuery.isBlank() ||
                            t.merchant.contains(searchQuery, ignoreCase = true) ||
                            t.category.contains(searchQuery, ignoreCase = true))

        val allCount = transactionList.count { matchesSearch(it) }
        val outCount = transactionList.count { !it.isIncome && matchesSearch(it) }
        val inCount = transactionList.count { it.isIncome && matchesSearch(it) }

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val gap = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) }
        tabs.addView(tab("All $allCount", typeFilter == "all") { typeFilter = "all"; transactions() }, gap)
        tabs.addView(tab("Money out $outCount", typeFilter == "out") { typeFilter = "out"; transactions() }, LinearLayout.LayoutParams(gap))
        tabs.addView(tab("Money in $inCount", typeFilter == "in") { typeFilter = "in"; transactions() }, LinearLayout.LayoutParams(gap))
        add(tabs)

        val headings = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), 0, dp(12), 0) }
        fun heading(text: String) = TextView(this).apply { this.text = text; textSize = 11f; setTextColor(grey); setTypeface(null, Typeface.BOLD) }
        headings.addView(heading("TRANSACTION"), LinearLayout.LayoutParams(0, -2, 1f))
        headings.addView(heading("CATEGORY"), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
        headings.addView(heading("AMOUNT").apply { gravity = Gravity.END }, LinearLayout.LayoutParams(dp(90), -2))
        add(headings)

        val visibleCount = when (typeFilter) { "out" -> outCount; "in" -> inCount; else -> allCount }
        if (visibleCount == 0) {
            label(if (transactionList.isEmpty()) "No transactions yet" else "No transactions here")
        } else {
            val flagged = overLimitCategories()
            transactionList.forEachIndexed { index, t ->
                if (typeFilter == "out" && t.isIncome) return@forEachIndexed
                if (typeFilter == "in" && !t.isIncome) return@forEachIndexed
                if (!matchesSearch(t)) return@forEachIndexed
                transactionRow(t, !t.isIncome && t.category in flagged) { addTransaction(index) }
            }
        }
    }

    private fun addTransaction(editIndex: Int = -1) {
        loadData()
        val existing = if (editIndex >= 0) transactionList[editIndex] else null
        page("add", if (existing == null) "Add transaction" else "Edit transaction")

        // Plain text keyboard on purpose, so invalid input (text, negatives) can be typed and validated.
        val amount = field("Amount, e.g. 12.50", InputType.TYPE_CLASS_TEXT)
        val merchant = field("Note / merchant (required)", InputType.TYPE_CLASS_TEXT)

        val typeGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val expenseBtn = RadioButton(this).apply { text = "Expense"; id = View.generateViewId(); isChecked = true }
        val incomeBtn = RadioButton(this).apply { text = "Income"; id = View.generateViewId() }
        typeGroup.addView(expenseBtn)
        typeGroup.addView(incomeBtn)
        add(typeGroup)

        val categories = categoryList.toList()
        val category = Spinner(this)
        category.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categories)
        add(category)

        if (existing != null) {
            amount.setText(existing.amount.toString())
            merchant.setText(existing.merchant)
            incomeBtn.isChecked = existing.isIncome
            expenseBtn.isChecked = !existing.isIncome
            category.setSelection(categories.indexOf(existing.category).coerceAtLeast(0))
        }

        val pickedDate = java.util.Calendar.getInstance()
        val dateFormat = java.text.SimpleDateFormat("MMM d", java.util.Locale.US)
        var dateText = existing?.date ?: dateFormat.format(pickedDate.time)

        val dateButton = Button(this).apply {
            text = "Date: $dateText"
            isAllCaps = false
        }
        dateButton.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    pickedDate.set(year, month, day)
                    dateText = dateFormat.format(pickedDate.time)
                    dateButton.text = "Date: $dateText"
                },
                pickedDate.get(java.util.Calendar.YEAR),
                pickedDate.get(java.util.Calendar.MONTH),
                pickedDate.get(java.util.Calendar.DAY_OF_MONTH),
            ).show()
        }
        add(dateButton)

        button("Save") {
            val amountText = amount.text.toString().trim()
            val noteText = merchant.text.toString().trim()

            // 1) Empty required fields -> red fields + popup
            val missing = mutableListOf<String>()
            if (amountText.isEmpty()) { missing.add("Amount"); markInvalid(amount) }
            if (noteText.isEmpty()) { missing.add("Note / merchant"); markInvalid(merchant) }
            if (missing.isNotEmpty()) { showMissing(missing); return@button }

            // 2) Invalid amount (text, negative, zero) -> red field, no save
            val amountValue = parseAmount(amountText)
            if (amountValue == null) {
                markInvalid(amount, "Enter a positive number like 12.50")
                return@button
            }

            val newTransaction = Transaction(
                amount = amountValue,
                merchant = noteText,
                isIncome = incomeBtn.isChecked,
                category = category.selectedItem.toString(),
                date = dateText,
            )
            if (existing == null) transactionList.add(0, newTransaction) else transactionList[editIndex] = newTransaction
            saveTransactions()

            // 3) Overspending detection
            val warnings = overspendingMessages(newTransaction)
            if (warnings.isEmpty()) {
                transactions()
            } else {
                AlertDialog.Builder(this)
                    .setTitle("⚠ Overspending detected")
                    .setMessage(warnings.joinToString("\n\n"))
                    .setCancelable(false)
                    .setPositiveButton("OK") { _, _ -> transactions() }
                    .show()
            }
        }
        if (existing != null) {
            button("Delete") {
                AlertDialog.Builder(this)
                    .setTitle("Delete this transaction?")
                    .setMessage("This can't be undone.")
                    .setPositiveButton("Delete") { _, _ ->
                        transactionList.removeAt(editIndex)
                        saveTransactions()
                        transactions()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }

        button("Cancel") { transactions() }
    }

    private fun summaryCard(
        title: String,
        value: String,
        highlighted: Boolean = false,
        valueColor: Int = green,
        faded: Boolean = highlighted
    ): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(if (highlighted) sage else Color.WHITE)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            addView(TextView(this@MainActivity).apply {
                text = title; textSize = 13f; setTextColor(grey)
            })
            addView(TextView(this@MainActivity).apply {
                text = value; textSize = 20f; setTextColor(valueColor); setTypeface(null, Typeface.BOLD)
                if (faded) alpha = 0.3f
            })
        }
    }

    private fun sideBySide(left: View, right: View) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(left, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(10) })
        row.addView(right, LinearLayout.LayoutParams(0, -2, 1f))
        add(row)
    }

    private fun tab(title: String, selected: Boolean, onTap: () -> Unit): View {
        return TextView(this).apply {
            text = title
            textSize = 13f
            setTextColor(if (selected) Color.WHITE else grey)
            background = rounded(if (selected) green else Color.TRANSPARENT)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { onTap() }
        }
    }

    private fun transactionRow(t: Transaction, overLimit: Boolean, onTap: () -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { onTap() }
        }

        val name = if (t.merchant.isBlank()) t.category else t.merchant
        row.addView(TextView(this).apply {
            text = "$name\n${t.date}"
            textSize = 14f
            setTextColor(green)
            maxLines = 2
        }, LinearLayout.LayoutParams(0, -2, 1f))

        row.addView(TextView(this).apply {
            text = if (overLimit) "⚠ ${t.category}" else t.category
            textSize = 12f
            setTextColor(if (overLimit) red else green)
            background = GradientDrawable().apply {
                setColor(if (overLimit) redTint else if (t.isIncome) sage else tagColor)
                cornerRadius = dp(6).toFloat()
            }
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })

        row.addView(TextView(this).apply {
            text = (if (t.isIncome) "+" else "-") + formatMoney(t.amount)
            textSize = 14f
            setTextColor(green)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.END
        }, LinearLayout.LayoutParams(dp(90), -2))

        add(row)
    }

    @Deprecated("Legacy back navigation")
    override fun onBackPressed() {
        when (screen) {
            "settings", "transactions", "budget", "insights" -> dashboard()
            "categories" -> settings()
            "add" -> transactions()
            "dashboard" -> { email = ""; login() }
            else -> super.onBackPressed()
        }
    }
}

data class Transaction(
    val amount: Double,
    val merchant: String,
    val isIncome: Boolean,
    val category: String,
    val date: String,
)

data class Contact(
    val value: String,
    val label: String,
)
