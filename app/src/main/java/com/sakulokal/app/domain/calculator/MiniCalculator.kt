package com.sakulokal.app.domain.calculator

/**
 * Kalkulator mini berbasis bilangan bulat Long (tanpa Float/Double) untuk kolom nominal cepat.
 * Mendukung operator +, -, *, / (atau × dan ÷) dengan prioritas operator standar.
 */
object MiniCalculator {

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

        // Tahap 1: evaluasi perkalian dan pembagian
        val addSubList = mutableListOf<String>()
        var i = 0
        var acc = tokens[0].toLong()
        i = 1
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

        // Tahap 2: evaluasi penjumlahan dan pengurangan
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
