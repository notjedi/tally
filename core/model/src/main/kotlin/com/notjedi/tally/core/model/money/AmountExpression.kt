package com.notjedi.tally.core.model.money

import java.math.BigDecimal
import java.math.RoundingMode

/** Keys the calculator keypad sends. Mirrors the design-system keypad. */
sealed interface ExpressionKey {
    data class Digit(val value: Int) : ExpressionKey {
        init {
            require(value in 0..9)
        }
    }

    data object Dot : ExpressionKey
    data class Op(val op: Operator) : ExpressionKey
    data object Backspace : ExpressionKey
    data object Clear : ExpressionKey
}

enum class Operator(val symbol: Char) { Plus('+'), Minus('−'), Times('×') }

sealed interface AmountResult {
    /** Nothing typed yet. */
    data object Empty : AmountResult

    data class Valid(val money: Money) : AmountResult

    data class Invalid(val reason: Reason) : AmountResult

    enum class Reason { NotPositive, TooLarge, Incomplete }
}

/**
 * Immutable keypad expression: numbers joined by +, − and ×. × binds tighter than + and −.
 *
 * Typing rules:
 * - at most [maxDecimals] digits after a dot in each number (the currency's minor digits)
 * - one dot per number; a leading dot becomes "0."
 * - pressing an operator right after another operator replaces it
 * - an operator can't start the expression
 */
class AmountExpression private constructor(
    val text: String,
    private val maxDecimals: Int,
) {
    fun input(key: ExpressionKey): AmountExpression = when (key) {
        is ExpressionKey.Digit -> appendDigit(key.value)
        ExpressionKey.Dot -> appendDot()
        is ExpressionKey.Op -> appendOperator(key.op)
        ExpressionKey.Backspace -> copy(text.dropLast(1))
        ExpressionKey.Clear -> copy("")
    }

    /** True when the text contains an operator, so the UI should show a live "= ₹405" line. */
    val hasOperator: Boolean get() = text.any { isOperator(it) }

    fun evaluate(currency: CurrencyUnit, max: Money = maxAmount(currency)): AmountResult {
        if (text.isEmpty()) return AmountResult.Empty
        val tokens = tokenize(text.trimEnd { isOperator(it) || it == '.' }) ?: return AmountResult.Invalid(AmountResult.Reason.Incomplete)
        val value = evaluateTokens(tokens)
        val money = try {
            Money.of(value, currency)
        } catch (_: ArithmeticException) {
            return AmountResult.Invalid(AmountResult.Reason.TooLarge)
        }
        return when {
            money.minor <= 0 -> AmountResult.Invalid(AmountResult.Reason.NotPositive)
            money > max -> AmountResult.Invalid(AmountResult.Reason.TooLarge)
            else -> AmountResult.Valid(money)
        }
    }

    private fun currentNumber(): String = text.takeLastWhile { !isOperator(it) }

    private fun appendDigit(d: Int): AmountExpression {
        val number = currentNumber()
        val dot = number.indexOf('.')
        if (dot >= 0 && number.length - dot - 1 >= maxDecimals) return this
        if (number == "0") return copy(text.dropLast(1) + d) // no leading zeros
        if (text.length >= MAX_LENGTH) return this
        return copy(text + d)
    }

    private fun appendDot(): AmountExpression {
        if (maxDecimals == 0) return this
        val number = currentNumber()
        if ('.' in number) return this
        return copy(text + if (number.isEmpty()) "0." else ".")
    }

    private fun appendOperator(op: Operator): AmountExpression {
        if (text.isEmpty()) return this
        val base = text.trimEnd('.')
        return if (isOperator(base.last())) copy(base.dropLast(1) + op.symbol) else copy(base + op.symbol)
    }

    private fun copy(newText: String) = AmountExpression(newText, maxDecimals)

    override fun equals(other: Any?) = other is AmountExpression && other.text == text && other.maxDecimals == maxDecimals
    override fun hashCode() = text.hashCode() * 31 + maxDecimals
    override fun toString() = text

    companion object {
        private const val MAX_LENGTH = 32

        fun empty(currency: CurrencyUnit) = AmountExpression("", currency.fractionDigits)

        /** Pre-fills the keypad when editing an existing amount. */
        fun of(money: Money): AmountExpression {
            val plain = money.toBigDecimal().stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
            return AmountExpression(plain.toPlainString(), money.currency.fractionDigits)
        }

        /** ₹1,00,00,00,000 (one hundred crore) — a typo guard, not a business rule. */
        fun maxAmount(currency: CurrencyUnit) = Money.of(BigDecimal("1000000000"), currency)

        private fun isOperator(c: Char) = Operator.entries.any { it.symbol == c }

        private sealed interface Token {
            data class Num(val value: BigDecimal) : Token
            data class Op(val op: Operator) : Token
        }

        private fun tokenize(s: String): List<Token>? {
            if (s.isEmpty()) return null
            val out = mutableListOf<Token>()
            val buf = StringBuilder()
            for (c in s) {
                if (isOperator(c)) {
                    if (buf.isEmpty()) return null
                    out += Token.Num(BigDecimal(buf.toString()))
                    buf.clear()
                    out += Token.Op(Operator.entries.first { it.symbol == c })
                } else {
                    buf.append(c)
                }
            }
            if (buf.isEmpty()) return null
            out += Token.Num(BigDecimal(buf.toString()))
            return out
        }

        /** Two passes: × first, then + and − left to right. */
        private fun evaluateTokens(tokens: List<Token>): BigDecimal {
            val terms = mutableListOf<BigDecimal>()
            val ops = mutableListOf<Operator>()
            var current = (tokens[0] as Token.Num).value
            var i = 1
            while (i < tokens.size) {
                val op = (tokens[i] as Token.Op).op
                val next = (tokens[i + 1] as Token.Num).value
                if (op == Operator.Times) {
                    current = current.multiply(next)
                } else {
                    terms += current
                    ops += op
                    current = next
                }
                i += 2
            }
            terms += current
            var result = terms[0]
            ops.forEachIndexed { idx, op ->
                result = if (op == Operator.Plus) result.add(terms[idx + 1]) else result.subtract(terms[idx + 1])
            }
            return result.setScale(8, RoundingMode.HALF_EVEN)
        }
    }
}
