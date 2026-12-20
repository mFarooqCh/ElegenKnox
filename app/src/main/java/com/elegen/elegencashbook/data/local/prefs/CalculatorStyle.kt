package com.elegen.elegencashbook.data.local.prefs

/** Amount-field Calculator Style (GLOSSARY). Persisted by [key]; default is [INLINE]. */
enum class CalculatorStyle(val key: String, val label: String, val desc: String) {
    INLINE("inline", "Inline", "Type sums like 500+250×2 with operator chips"),
    KEYPAD("keypad", "Keypad", "Large calculator keypad instead of the keyboard"),
    TALLY("tally", "Tally", "Add items one by one, total fills the amount");

    companion object {
        fun fromKey(key: String?): CalculatorStyle = entries.firstOrNull { it.key == key } ?: INLINE
    }
}
