package com.sakulokal.app.ui.theme

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Menampilkan angka langsung sebagai "Rp. 1.250.000" di dalam kolom input
 * tanpa mengubah nilai string digit murni yang disimpan oleh state Compose.
 */
class RupiahVisualTransformation(
    private val prefix: String = "Rp. "
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) {
            return TransformedText(
                AnnotatedString(prefix),
                object : OffsetMapping {
                    override fun originalToTransformed(offset: Int): Int = prefix.length
                    override fun transformedToOriginal(offset: Int): Int = 0
                }
            )
        }

        val isNegative = raw.startsWith("-")
        val digits = if (isNegative) raw.substring(1) else raw

        val formatted = buildString {
            if (isNegative) append('-')
            append(prefix)
            for (i in digits.indices) {
                append(digits[i])
                val remaining = digits.length - 1 - i
                if (remaining > 0 && remaining % 3 == 0) {
                    append('.')
                }
            }
        }

        val origToTrans = IntArray(raw.length + 1)
        val transToOrig = IntArray(formatted.length + 1)

        var rIdx = 0
        var tIdx = 0

        if (isNegative) {
            origToTrans[0] = 0
            transToOrig[0] = 0
            tIdx = 1 // '-'
            rIdx = 1
        }
        // Prefix sits right before the first digit
        val prefixStart = tIdx
        for (p in 0..prefix.length) {
            if (prefixStart + p < transToOrig.size) {
                transToOrig[prefixStart + p] = rIdx
            }
        }
        origToTrans[rIdx] = prefixStart + prefix.length
        tIdx += prefix.length

        for (i in digits.indices) {
            origToTrans[rIdx] = tIdx
            transToOrig[tIdx] = rIdx
            tIdx++
            rIdx++

            val remaining = digits.length - 1 - i
            if (remaining > 0 && remaining % 3 == 0) {
                // Grouping dot maps back to current original offset
                transToOrig[tIdx] = rIdx
                tIdx++
            }
        }
        origToTrans[raw.length] = formatted.length
        transToOrig[formatted.length] = raw.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                origToTrans[offset.coerceIn(0, raw.length)]

            override fun transformedToOriginal(offset: Int): Int =
                transToOrig[offset.coerceIn(0, formatted.length)]
        }

        return TransformedText(AnnotatedString(formatted), mapping)
    }
}
