package com.elegen.elegencashbook.ui

import android.content.Context
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import com.elegen.elegencashbook.R
import com.elegen.elegencashbook.core.money.AmountExpression
import com.elegen.elegencashbook.core.money.Money
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputLayout

/**
 * Front-ends for the three Calculator Styles in [EntryFormDialog]. None of them does arithmetic:
 * each only builds expression text, and [AmountExpression] is the one evaluator behind all three.
 */
internal object AmountCalculatorPanels {

    private const val OPERATORS = "+−×÷-*/xX"

    fun errorMessage(error: AmountExpression.Error): String = when (error) {
        AmountExpression.Error.EMPTY -> "Enter amount"
        AmountExpression.Error.MALFORMED -> "Invalid amount"
        AmountExpression.Error.DIVIDE_BY_ZERO -> "Can't divide by zero"
        AmountExpression.Error.NOT_POSITIVE -> "Amount must be greater than 0"
    }

    /** Inline: operator chips under the field and a live "= Rs …" result. */
    fun setUpInline(root: View, etAmount: EditText) {
        acceptExpressions(etAmount)
        val chips = root.findViewById<LinearLayout>(R.id.calc_chips).apply { visibility = View.VISIBLE }
        listOf("+", "−", "×", "÷").forEachIndexed { i, op ->
            chips.addView(
                calcButton(root.context, op, outlined = true) { etAmount.insertAtCursor(op) },
                LinearLayout.LayoutParams(0, dp(root.context, 44), 1f).apply { if (i > 0) marginStart = dp(root.context, 8) },
            )
        }
        val result = root.findViewById<TextView>(R.id.tv_calc_result)
        etAmount.doAfterTextChanged { text ->
            val expr = text?.toString().orEmpty()
            if (expr.none { it in OPERATORS }) { result.visibility = View.GONE; return@doAfterTextChanged }
            result.text = when (val r = AmountExpression.evaluate(expr)) {
                is AmountExpression.Result.Ok -> "= Rs ${r.amount.formatGrouped()}"
                is AmountExpression.Result.Err ->
                    if (r.error == AmountExpression.Error.MALFORMED) "" else errorMessage(r.error) // still typing
            }
            result.visibility = if (result.text.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    /** Keypad: a calculator keypad panel stands in for the system keyboard while the amount field has focus. */
    fun setUpKeypad(root: View, etAmount: EditText, layoutAmount: TextInputLayout) {
        val context = root.context
        acceptExpressions(etAmount)
        etAmount.showSoftInputOnFocus = false
        val keypad = root.findViewById<LinearLayout>(R.id.calc_keypad)
        val rows = listOf(
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "−"),
            listOf(".", "0", "⌫", "+"),
            listOf("="),
        )
        rows.forEach { keys ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            keys.forEach { key ->
                val button = calcButton(context, key, outlined = key != "=") {
                    when (key) {
                        "⌫" -> etAmount.backspace()
                        "=" -> when (val r = AmountExpression.evaluate(etAmount.text.toString())) {
                            is AmountExpression.Result.Ok -> {
                                etAmount.setText(r.amount.format()); etAmount.setSelection(etAmount.length())
                                layoutAmount.error = null
                            }
                            is AmountExpression.Result.Err -> layoutAmount.error = errorMessage(r.error)
                        }
                        else -> etAmount.insertAtCursor(key)
                    }
                }.apply { textSize = 20f }
                if (key == "⌫") button.setOnLongClickListener { etAmount.text.clear(); true }
                row.addView(button, LinearLayout.LayoutParams(0, dp(context, 52), 1f).apply {
                    marginStart = dp(context, 3); marginEnd = dp(context, 3)
                })
            }
            keypad.addView(row)
        }
        etAmount.setOnFocusChangeListener { v, hasFocus ->
            keypad.visibility = if (hasFocus) View.VISIBLE else View.GONE
            if (hasFocus) {
                (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(v.windowToken, 0)
            }
        }
    }

    /**
     * Tally: a list of items (amount + optional label) whose total fills the amount field.
     * Returns the Tally's expression source plus a confirm action; the form calls confirm on save too.
     */
    fun setUpTally(root: View, etAmount: EditText, etRemark: EditText): Tally {
        val context = root.context
        val panel = root.findViewById<LinearLayout>(R.id.tally_panel).apply { visibility = View.VISIBLE }
        val items = root.findViewById<LinearLayout>(R.id.tally_items)
        val total = root.findViewById<TextView>(R.id.tv_tally_total)
        val startingAmount = etAmount.text.toString().trim()

        // The field only shows the total; items are edited in the panel.
        etAmount.keyListener = null
        etAmount.isFocusable = false
        etAmount.isCursorVisible = false
        etAmount.setOnClickListener { panel.visibility = View.VISIBLE }

        fun rows() = (0 until items.childCount).map { items.getChildAt(it) }
        fun amountOf(row: View) = row.findViewById<EditText>(R.id.et_tally_amount).text.toString().trim()
        fun labelOf(row: View) = row.findViewById<EditText>(R.id.et_tally_label).text.toString().trim()
        fun expression() = rows().map(::amountOf).filter { it.isNotEmpty() }.joinToString("+")

        fun refresh() {
            when (val r = AmountExpression.evaluate(expression())) {
                is AmountExpression.Result.Ok -> {
                    etAmount.setText(r.amount.format()); total.text = "Total: Rs ${r.amount.formatGrouped()}"
                }
                is AmountExpression.Result.Err -> {
                    etAmount.setText("")
                    total.text = if (r.error == AmountExpression.Error.EMPTY) "Total: Rs 0" else errorMessage(r.error)
                }
            }
        }

        fun addRow(amount: String = "") {
            val row = LayoutInflater.from(context).inflate(R.layout.item_tally_row, items, false)
            row.findViewById<EditText>(R.id.et_tally_amount).apply { setText(amount); doAfterTextChanged { refresh() } }
            row.findViewById<ImageButton>(R.id.btn_tally_remove).setOnClickListener { items.removeView(row); refresh() }
            items.addView(row)
        }

        var remarkPrefilled = false
        fun confirm() {
            if (AmountExpression.evaluate(expression()) !is AmountExpression.Result.Ok) return
            panel.visibility = View.GONE
            if (remarkPrefilled || etRemark.text.toString().isNotBlank()) return
            val labelled = rows().filter { labelOf(it).isNotEmpty() && amountOf(it).isNotEmpty() }
                .joinToString(", ") { "${labelOf(it)} ${Money.parse(amountOf(it))?.format() ?: amountOf(it)}" }
            if (labelled.isEmpty()) return
            etRemark.setText(labelled)
            remarkPrefilled = true
        }

        root.findViewById<MaterialButton>(R.id.btn_tally_add).setOnClickListener {
            addRow(); rows().last().findViewById<EditText>(R.id.et_tally_amount).requestFocus()
        }
        root.findViewById<MaterialButton>(R.id.btn_tally_done).setOnClickListener { confirm() }

        addRow(startingAmount) // editing: the existing amount is the first item
        refresh()
        return Tally(expression = ::expression, confirm = ::confirm)
    }

    class Tally(val expression: () -> String, val confirm: () -> Unit)

    /** Lets the field hold operators while keeping the numeric keyboard (Inline) or no keyboard (Keypad). */
    private fun acceptExpressions(et: EditText) {
        et.keyListener = DigitsKeyListener.getInstance("0123456789. $OPERATORS")
        et.setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
    }

    private fun EditText.insertAtCursor(s: String) {
        val a = selectionStart.coerceAtLeast(0)
        val b = selectionEnd.coerceAtLeast(0)
        text.replace(minOf(a, b), maxOf(a, b), s)
    }

    private fun EditText.backspace() {
        val a = selectionStart.coerceAtLeast(0)
        val b = selectionEnd.coerceAtLeast(0)
        when {
            a != b -> text.delete(minOf(a, b), maxOf(a, b))
            a > 0 -> text.delete(a - 1, a)
        }
    }

    private fun calcButton(context: Context, label: String, outlined: Boolean, onClick: () -> Unit): MaterialButton {
        val styleAttr = if (outlined) com.google.android.material.R.attr.materialButtonOutlinedStyle
        else com.google.android.material.R.attr.materialButtonStyle
        return MaterialButton(context, null, styleAttr).apply {
            text = label
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 0)
            insetTop = 0
            insetBottom = 0
            setOnClickListener { onClick() }
        }
    }

    private fun dp(context: Context, value: Int) = (value * context.resources.displayMetrics.density).toInt()
}
