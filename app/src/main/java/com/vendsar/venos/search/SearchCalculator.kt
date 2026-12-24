package com.vendsar.venos.search

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** A calculation typed into the search and its answer. */
internal data class Calculation(val value: BigDecimal) {
    /** The answer to copy: plain digits, a dot before any decimals, no grouping. */
    val plain: String get() = value.stripTrailingZeros().toPlainString()
}

/**
 * Reads [text] as arithmetic, such as "125000*3", "50rb x 4", "15% dari 80000" or "80.000 + 10%". Returns null
 * unless it is a whole calculation with at least two numbers, so a year or a phone number is not taken as one.
 *
 * Numbers may group thousands with dots as in Indonesian ("2.500") and use a comma for decimals ("2,5"); "rb",
 * "ribu" and "k" multiply by a thousand, "jt" and "juta" by a million. A percentage after + or - is taken from
 * the number before it, and "dari" or "of" takes a percentage of what follows.
 */
internal fun calculate(text: String): Calculation? {
    val tokens = tokenize(text.trim().lowercase(Locale.ROOT)) ?: return null
    if (tokens.count { it is Token.Number } < 2) return null
    if (tokens.none { it is Token.Operator }) return null
    val parser = Parser(tokens)
    val result = runCatching { parser.expression() }.getOrNull() ?: return null
    if (!parser.done) return null
    return Calculation(result.number.round(Precision))
}

/** [calculation] for display in [locale], such as "375.000" in Indonesian or "375,000" in English. */
internal fun formatCalculation(calculation: Calculation, locale: Locale): String {
    val format = DecimalFormat("#,##0.##########", DecimalFormatSymbols.getInstance(locale))
    format.roundingMode = RoundingMode.HALF_UP
    return format.format(calculation.value)
}

private val Precision = MathContext(16, RoundingMode.HALF_UP)
private val Hundred = BigDecimal(100)

private sealed interface Token {
    data class Number(val value: BigDecimal) : Token
    data class Operator(val symbol: Char) : Token
    data object Open : Token
    data object Close : Token
}

/** Multiplier words, longest first so "ribu" is not read as "r" and "ibu". */
private val Multipliers = listOf(
    "juta" to BigDecimal(1_000_000), "ribu" to BigDecimal(1_000), "jt" to BigDecimal(1_000_000),
    "rb" to BigDecimal(1_000), "k" to BigDecimal(1_000),
)
private val OfWords = listOf("dari", "of")

private fun tokenize(text: String): List<Token>? {
    val tokens = mutableListOf<Token>()
    var index = 0
    while (index < text.length) {
        val char = text[index]
        when {
            char.isWhitespace() -> index++
            char.isDigit() || (char == '.' || char == ',') && text.getOrNull(index + 1)?.isDigit() == true -> {
                val start = index
                while (index < text.length && (text[index].isDigit() || text[index] == '.' || text[index] == ',')) index++
                var number = parseNumber(text.substring(start, index)) ?: return null
                // A multiplier may follow after a space too, as in "2 juta".
                var wordStart = index
                while (wordStart < text.length && text[wordStart].isWhitespace()) wordStart++
                val rest = text.substring(wordStart)
                val multiplier = Multipliers.firstOrNull { (word, _) ->
                    rest.startsWith(word) && rest.getOrNull(word.length)?.isLetter() != true
                }
                if (multiplier != null) {
                    number = number.multiply(multiplier.second)
                    index = wordStart + multiplier.first.length
                }
                tokens += Token.Number(number)
            }
            char in "+-*/^%" -> { tokens += Token.Operator(char); index++ }
            char == '×' || char == 'x' -> { tokens += Token.Operator('*'); index++ }
            char == '÷' || char == ':' -> { tokens += Token.Operator('/'); index++ }
            char == '−' -> { tokens += Token.Operator('-'); index++ }
            char == '(' -> { tokens += Token.Open; index++ }
            char == ')' -> { tokens += Token.Close; index++ }
            else -> {
                val word = OfWords.firstOrNull { text.startsWith(it, index) && text.getOrNull(index + it.length)?.isLetter() != true }
                    ?: return null
                tokens += Token.Operator('o')
                index += word.length
            }
        }
    }
    return tokens
}

private val DotThousands = Regex("[1-9]\\d{0,2}(\\.\\d{3})+")
private val CommaThousands = Regex("[1-9]\\d{0,2}(,\\d{3}){2,}")

/** One number as typed, in Indonesian or English notation. */
private fun parseNumber(raw: String): BigDecimal? {
    // A leading zero, as in "0812-3456", is a phone number or a code rather than arithmetic.
    if (raw.length > 1 && raw[0] == '0' && raw[1].isDigit()) return null
    val text = when {
        '.' in raw && ',' in raw ->
            if (raw.lastIndexOf(',') > raw.lastIndexOf('.')) raw.replace(".", "").replace(',', '.') else raw.replace(",", "")
        DotThousands.matches(raw) -> raw.replace(".", "")
        CommaThousands.matches(raw) -> raw.replace(",", "")
        ',' in raw -> raw.replace(',', '.')
        else -> raw
    }
    if (text.count { it == '.' } > 1) return null
    return text.toBigDecimalOrNull()
}

private class Value(val number: BigDecimal, val percent: Boolean = false)

/** Recursive descent over the usual precedence: + and -, then *, / and "of", then a sign, then ^, then %. */
private class Parser(private val tokens: List<Token>) {
    private var index = 0
    val done get() = index == tokens.size

    private fun peek() = tokens.getOrNull(index)
    private fun operator(vararg symbols: Char): Char? =
        (peek() as? Token.Operator)?.symbol?.takeIf { it in symbols }?.also { index++ }

    fun expression(): Value {
        var left = term()
        while (true) {
            val symbol = operator('+', '-') ?: return left
            val right = term()
            val amount = if (right.percent) left.number.multiply(right.number) else right.number
            left = Value(if (symbol == '+') left.number.add(amount) else left.number.subtract(amount))
        }
    }

    private fun term(): Value {
        var left = unary()
        while (true) {
            val symbol = operator('*', '/', 'o') ?: return left
            val right = unary()
            left = when (symbol) {
                '/' -> {
                    require(right.number.signum() != 0)
                    Value(left.number.divide(right.number, Precision))
                }
                else -> Value(left.number.multiply(right.number))
            }
        }
    }

    private fun unary(): Value {
        if (operator('-') != null) return unary().let { Value(it.number.negate(), it.percent) }
        if (operator('+') != null) return unary()
        return power()
    }

    private fun power(): Value {
        val base = postfix()
        if (operator('^') == null) return base
        val exponent = unary().number
        require(exponent.abs() <= BigDecimal(1000))
        val result = if (exponent.stripTrailingZeros().scale() <= 0) {
            val whole = exponent.toInt()
            if (whole >= 0) base.number.pow(whole, Precision) else BigDecimal.ONE.divide(base.number.pow(-whole, Precision), Precision)
        } else {
            val double = Math.pow(base.number.toDouble(), exponent.toDouble())
            require(double.isFinite())
            BigDecimal(double, Precision)
        }
        return Value(result)
    }

    private fun postfix(): Value {
        val value = primary()
        return if (operator('%') != null) Value(value.number.divide(Hundred, Precision), percent = true) else value
    }

    private fun primary(): Value = when (val token = peek()) {
        is Token.Number -> { index++; Value(token.value) }
        Token.Open -> {
            index++
            val inner = expression()
            require(peek() == Token.Close)
            index++
            Value(inner.number)
        }
        else -> throw IllegalArgumentException("Expected a number")
    }
}
