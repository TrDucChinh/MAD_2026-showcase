package com.proptit.mad.ultis

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

fun EditText.enableThousandsSeparator() {
    val formatter = DecimalFormat("#,###", DecimalFormatSymbols(Locale.US))
    var selfChange = false

    addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

        override fun afterTextChanged(s: Editable?) {
            if (selfChange) return
            val digits = s?.toString().orEmpty().filter { it.isDigit() }
            if (digits.isEmpty()) {
                if (s.isNullOrEmpty()) return
                selfChange = true
                setText("")
                selfChange = false
                return
            }

            val normalized = digits.trimStart('0').ifBlank { "0" }
            val formatted = runCatching {
                formatter.format(normalized.toLong())
            }.getOrElse { normalized }

            if (formatted == s.toString()) return
            selfChange = true
            setText(formatted)
            setSelection(formatted.length)
            selfChange = false
        }
    })

    val initialDigits = text?.toString().orEmpty().filter { it.isDigit() }
    if (initialDigits.isNotEmpty()) {
        val normalized = initialDigits.trimStart('0').ifBlank { "0" }
        val formatted = runCatching { formatter.format(normalized.toLong()) }.getOrElse { normalized }
        if (formatted != text?.toString()) {
            setText(formatted)
            setSelection(formatted.length)
        }
    }
}
