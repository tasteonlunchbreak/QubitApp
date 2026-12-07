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
    private lateinit var content: LinearLayout
    private var screen = "login"
    private var email = ""
    private var typeFilter = "all"
    private var searchQuery = ""
    private var categoryFilter = "All categories"
    private val transactionList = mutableListOf<Transaction>()
    private val prefs by lazy { getSharedPreferences("qubit_settings", MODE_PRIVATE) }
    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        email = savedInstanceState?.getString("email") ?: ""
        when (savedInstanceState?.getString("screen")) {
            "dashboard" -> dashboard()
            "settings" -> settings()
            "transactions" -> transactions()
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
        loadTransactions()
        val moneyIn = transactionList.filter { it.isIncome }.sumOf { it.amount }
        val moneyOut = transactionList.filter { !it.isIncome }.sumOf { it.amount }
        val balance = moneyIn - moneyOut
        label("Sample financial data")
        add(TextView(this).apply { text = "Total balance\n" + formatMoney(balance); textSize = 26f; setTextColor(Color.WHITE); background = rounded(green); setPadding(dp(20), dp(24), dp(20), dp(24)) })
        label("In: ${formatMoney(moneyIn)}    Out: ${formatMoney(moneyOut)}")
        label("Monthly budget", 20, true)
        label("\$600 of \$1,000 spent")
        add(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = 60; progressTintList = android.content.res.ColorStateList.valueOf(green) })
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
        button("Transactions") { transactions() }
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

    private fun transactions() {
        page("transactions", "Transaction History")
        loadTransactions()
        label("See where it went. Feel good about where you're going.")


        val thisMonth = java.text.SimpleDateFormat("MMM", java.util.Locale.US).format(java.util.Date())
        val monthList = transactionList.filter { it.date.startsWith(thisMonth) }
        val spentThisMonth = monthList.filter { !it.isIncome }.sumOf { it.amount }
        val inThisMonth = monthList.filter { it.isIncome }.sumOf { it.amount }
        val balance = transactionList.filter { it.isIncome }.sumOf { it.amount } -
                transactionList.filter { !it.isIncome }.sumOf { it.amount }
        sideBySide(summaryCard("Spent this month", formatMoney(spentThisMonth)),
            summaryCard("Money in", formatMoney(inThisMonth)))
        sideBySide(summaryCard("Balance", formatMoney(balance)),
            summaryCard("Budget remaining", "Not set", highlighted = true))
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
        val categoryPicker = Spinner(this).apply {
            background = rounded(Color.WHITE)
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, categoryOptions)
            setSelection(categoryOptions.indexOf(categoryFilter).coerceAtLeast(0))
        }
        categoryPicker.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                val picked = categoryOptions[position]
                if (picked != categoryFilter) {
                    categoryFilter = picked
                    transactions()
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }
        add(categoryPicker)

        fun matchesSearch(t: Transaction): Boolean =
            (categoryFilter == "All categories" || t.category == categoryFilter) &&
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
        headings.addView(heading("AMOUNT").apply { gravity = android.view.Gravity.END }, LinearLayout.LayoutParams(dp(90), -2))
        add(headings)

        val visibleCount = when (typeFilter) { "out" -> outCount; "in" -> inCount; else -> allCount }
        if (visibleCount == 0) {
            label(if (transactionList.isEmpty()) "No transactions yet" else "No transactions here")
        } else {
            transactionList.forEachIndexed { index, t ->
                if (typeFilter == "out" && t.isIncome) return@forEachIndexed
                if (typeFilter == "in" && !t.isIncome) return@forEachIndexed
                if (!matchesSearch(t)) return@forEachIndexed   // STEP 5 (NEW)

                transactionRow(t) { addTransaction(index) }
            }
        }

        button("Dashboard") { dashboard() }
    }

    private fun addTransaction(editIndex: Int = -1) {
        val existing = if (editIndex >= 0) transactionList[editIndex] else null
        page("add", if (existing == null) "Add transaction" else "Edit transaction")

        val amount = field("Amount, e.g. 12.50", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        val merchant = field("Merchant (optional)", InputType.TYPE_CLASS_TEXT)

        val typeGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val expenseBtn = RadioButton(this).apply { text = "Expense"; id = View.generateViewId(); isChecked = true }
        val incomeBtn = RadioButton(this).apply { text = "Income"; id = View.generateViewId() }
        typeGroup.addView(expenseBtn)
        typeGroup.addView(incomeBtn)
        add(typeGroup)

        val categories = listOf("Food", "Groceries", "Rent", "Utilities", "Entertainment", "Transportation", "Paycheck", "Other")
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

        val pickedDate = java.util.Calendar.getInstance()   // starts as today
        val dateFormat = java.text.SimpleDateFormat("MMM d", java.util.Locale.US)
        var dateText = existing?.date ?: dateFormat.format(pickedDate.time)

        val dateButton = Button(this).apply {
            text = "Date: " + dateFormat.format(pickedDate.time)
            isAllCaps = false
        }
        dateButton.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    pickedDate.set(year, month, day)
                    dateButton.text = "Date: " + dateFormat.format(pickedDate.time)
                },
                pickedDate.get(java.util.Calendar.YEAR),
                pickedDate.get(java.util.Calendar.MONTH),
                pickedDate.get(java.util.Calendar.DAY_OF_MONTH),
            ).show()
        }
        add(dateButton)

        button("Save") {
            val amountValue = amount.text.toString().toDoubleOrNull()
            if (amountValue == null || amountValue <= 0) {
                amount.error = "Enter an amount like 12.50"
            } else {
                val newTransaction = Transaction(
                    amount = amountValue,
                    merchant = merchant.text.toString().trim(),
                    isIncome = incomeBtn.isChecked,
                    category = category.selectedItem.toString(),
                    date = dateText,
                )
                if (existing == null) {
                    transactionList.add(0, newTransaction)
                } else {
                    transactionList[editIndex] = newTransaction
                }
                saveTransactions()
                transactions()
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

    private fun summaryCard(title: String, value: String, highlighted: Boolean = false): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(if (highlighted) sage else Color.WHITE)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            addView(TextView(this@MainActivity).apply {
                text = title; textSize = 13f; setTextColor(grey)
            })
            addView(TextView(this@MainActivity).apply {
                text = value; textSize = 20f; setTextColor(green); setTypeface(null, Typeface.BOLD)
                if (highlighted) alpha = 0.3f   // faded, like the Figma "Budget remaining"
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

    private fun transactionRow(t: Transaction, onTap: () -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = rounded(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { onTap() }
        }

        val name = if (t.merchant.isBlank()) t.category else t.merchant
        val nameView = TextView(this).apply {
            text = "$name\n${t.date}"
            textSize = 14f
            setTextColor(green)
            maxLines = 2
        }
        row.addView(nameView, LinearLayout.LayoutParams(0, -2, 1f))

        val tagView = TextView(this).apply {
            text = t.category
            textSize = 12f
            setTextColor(green)
            background = GradientDrawable().apply { setColor(if (t.isIncome) sage else tagColor); cornerRadius = dp(6).toFloat() }
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        row.addView(tagView, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })

        val amountView = TextView(this).apply {
            text = (if (t.isIncome) "+" else "-") + formatMoney(t.amount)
            textSize = 14f
            setTextColor(green)
            setTypeface(null, Typeface.BOLD)
            gravity = android.view.Gravity.END
        }
        row.addView(amountView, LinearLayout.LayoutParams(dp(90), -2))

        add(row)
    }

    @Deprecated("Legacy back navigation")
    override fun onBackPressed() {
        when (screen) { "settings" -> dashboard(); "transactions" -> dashboard(); "add" -> transactions() ; "dashboard" -> { email = ""; login() }; else -> super.onBackPressed() }
    }
}

data class Transaction(
    val amount: Double,
    val merchant: String,
    val isIncome: Boolean,
    val category: String,
    val date: String,
)