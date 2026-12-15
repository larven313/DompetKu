package com.sakulokal.app.domain.calculator

import com.sakulokal.app.domain.formatter.IndonesianFormatters

/**
 * Kalkulator mini berbasis bilangan bulat Long (tanpa Float/Double) untuk kolom nominal cepat.
 * Mendukung operator +, -, *, / (atau × dan ÷) serta pemformatan live Rupiah langsung di kolom input.
 */
object MiniCalculator {

    private fun formatGroupedNumber(value: String): String {
        val parsed = value.toLongOrNull() ?: return value
        val raw = kotlin.math.abs(parsed).toString()
        val grouped = buildString {
            for (i in raw.indices) {
                append(raw[i])
                val rem = raw.length - 1 - i
                if (rem > 0 && rem % 3 == 0) append('.')
            }
        }
        return if (parsed < 0L) "-$grouped" else grouped
    }

    private fun formatWithPrefix(amount: Long): String {
        val grouped = formatGroupedNumber(kotlin.math.abs(amount).toString())
        return if (amount < 0L) "-Rp. $grouped" else "Rp. $grouped"
    }

    fun formatLiveExpressionDisplay(expression: String): String {
        val cleaned = expression
            .replace(".", "")
            .replace(",", "")
            .replace("*", "×")
            .replace("x", "×", ignoreCase = true)
            .replace("/", "÷")
            .replace(" ", "")
        if (cleaned.isEmpty()) return "Rp. 0"

        val out = StringBuilder()
        var numBuf = StringBuilder()
        var previousOperator: Char? = null

        fun flushNumber() {
            if (numBuf.isNotEmpty()) {
                val rawNum = numBuf.toString()
                val isScalarFactor = previousOperator == '×' || previousOperator == '÷'
                if (isScalarFactor) {
                    out.append(formatGroupedNumber(rawNum))
                } else {
                    val parsed = rawNum.toLongOrNull()
                    if (parsed != null) {
                        out.append(formatWithPrefix(parsed))
                    } else {
                        out.append("Rp. ").append(rawNum)
                    }
                }
                numBuf = StringBuilder()
            }
        }

        for (ch in cleaned) {
            if (ch.isDigit()) {
                numBuf.append(ch)
            } else if (ch in charArrayOf('+', '-', '×', '÷')) {
                flushNumber()
                out.append(' ').append(ch).append(' ')
                previousOperator = ch
            }
        }
        flushNumber()
        return out.toString().trim().ifEmpty { "Rp. 0" }
    }

    fun evaluateToLong(expression: String): Result<Long> {
        val cleaned = expression
            .replace(".", "")
            .replace(",", "")
            .replace("×", "*")
            .replace("x", "*")
            .replace("÷", "/")
            .replace(" ", "")
            .trim()

        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Ekspresi kosong"))
        }

        return runCatching {
            val tokens = tokenize(cleaned)
            val result = evaluateTokens(tokens)
            require(result >= 0L) { "Nominal hasil perhitungan tidak boleh negatif" }
            result
        }
    }

    private fun tokenize(input: String): List<String> {
        val tokens = mutableListOf<String>()
        var currentNumber = StringBuilder()

        for (index in input.indices) {
            val ch = input[index]
            when {
                ch.isDigit() -> currentNumber.append(ch)
                ch in charArrayOf('+', '-', '*', '/') -> {
                    if (currentNumber.isEmpty()) {
                        if (ch == '-' && tokens.isEmpty()) {
                            currentNumber.append(ch)
                        } else {
                            throw IllegalArgumentException("Operator berurutan tidak valid")
                        }
                    } else {
                        tokens.add(currentNumber.toString())
                        currentNumber = StringBuilder()
                        tokens.add(ch.toString())
                    }
                }
                else -> throw IllegalArgumentException("Karakter tidak dikenali: $ch")
            }
        }
        if (currentNumber.isNotEmpty()) {
            tokens.add(currentNumber.toString())
        } else {
            throw IllegalArgumentException("Ekspresi diakhiri operator")
        }
        return tokens
    }

    private fun evaluateTokens(tokens: List<String>): Long {
        if (tokens.isEmpty()) throw IllegalArgumentException("Token kosong")

        val addSubList = mutableListOf<String>()
        var acc = tokens[0].toLong()
        var i = 1
        while (i < tokens.size) {
            val op = tokens[i]
            val rhs = tokens[i + 1].toLong()
            when (op) {
                "*" -> acc = Math.multiplyExact(acc, rhs)
                "/" -> {
                    require(rhs != 0L) { "Pembagian dengan nol tidak diizinkan" }
                    acc /= rhs
                }
                "+", "-" -> {
                    addSubList.add(acc.toString())
                    addSubList.add(op)
                    acc = rhs
                }
            }
            i += 2
        }
        addSubList.add(acc.toString())

        var total = addSubList[0].toLong()
        var j = 1
        while (j < addSubList.size) {
            val op = addSubList[j]
            val rhs = addSubList[j + 1].toLong()
            total = when (op) {
                "+" -> Math.addExact(total, rhs)
                "-" -> Math.subtractExact(total, rhs)
                else -> total
            }
            j += 2
        }
        return total
    }
}
