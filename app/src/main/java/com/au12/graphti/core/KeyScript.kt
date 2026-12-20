package com.au12.graphti.core

import com.au12.graphti.core.CalcKey.*

/**
 * Turns typed text into the key presses that enter it on the calculator, using only what each key
 * does under the OS (the legends on the faceplate): letters are alpha + key, √( is 2nd + x², and so on.
 */
object KeyScript {
    class Result(val keys: List<CalcKey>, val unsupported: Set<Char>)

    private val tokens: List<Pair<String, List<CalcKey>>> = listOf(
        "sin⁻¹(" to listOf(SECOND, SIN), "asin(" to listOf(SECOND, SIN),
        "cos⁻¹(" to listOf(SECOND, COS), "acos(" to listOf(SECOND, COS),
        "tan⁻¹(" to listOf(SECOND, TAN), "atan(" to listOf(SECOND, TAN),
        "sin(" to listOf(SIN), "cos(" to listOf(COS), "tan(" to listOf(TAN),
        "log(" to listOf(LOG), "ln(" to listOf(LN),
        "10^(" to listOf(SECOND, LOG), "e^(" to listOf(SECOND, LN),
        "sqrt(" to listOf(SECOND, SQ), "√(" to listOf(SECOND, SQ),
        "Ans" to listOf(SECOND, NEG), "pi" to listOf(SECOND, POW), "π" to listOf(SECOND, POW),
        "->" to listOf(STO), "→" to listOf(STO), "<=" to listOf(SECOND, MATH, N6), ">=" to listOf(SECOND, MATH, N4),
        "!=" to listOf(SECOND, MATH, N2),
        "²" to listOf(SQ), "⁻¹" to listOf(INV), "ᴇ" to listOf(SECOND, COMMA),
        "{" to listOf(SECOND, LPAREN), "}" to listOf(SECOND, RPAREN), "[" to listOf(SECOND, MUL), "]" to listOf(SECOND, SUB),
        "=" to listOf(SECOND, MATH, N1), "≠" to listOf(SECOND, MATH, N2), ">" to listOf(SECOND, MATH, N3),
        "≥" to listOf(SECOND, MATH, N4), "<" to listOf(SECOND, MATH, N5), "≤" to listOf(SECOND, MATH, N6),
        "e" to listOf(SECOND, DIV), "i" to listOf(SECOND, DOT), "x" to listOf(XT),
        "+" to listOf(ADD), "*" to listOf(MUL), "×" to listOf(MUL), "/" to listOf(DIV), "÷" to listOf(DIV),
        "^" to listOf(POW), "(" to listOf(LPAREN), ")" to listOf(RPAREN), "," to listOf(COMMA), "." to listOf(DOT),
        "0" to listOf(N0), "1" to listOf(N1), "2" to listOf(N2), "3" to listOf(N3), "4" to listOf(N4),
        "5" to listOf(N5), "6" to listOf(N6), "7" to listOf(N7), "8" to listOf(N8), "9" to listOf(N9),
        "\n" to listOf(ENTER), "\"" to listOf(ALPHA, ADD), ":" to listOf(ALPHA, DOT), "?" to listOf(ALPHA, NEG),
    ).sortedByDescending { it.first.length }

    /** The key each letter is on, as printed in the alpha legends. */
    private val alphaKeys = mapOf(
        'A' to MATH, 'B' to APPS, 'C' to PRGM, 'D' to INV, 'E' to SIN, 'F' to COS, 'G' to TAN, 'H' to POW,
        'I' to SQ, 'J' to COMMA, 'K' to LPAREN, 'L' to RPAREN, 'M' to DIV, 'N' to LOG, 'O' to N7, 'P' to N8,
        'Q' to N9, 'R' to MUL, 'S' to LN, 'T' to N4, 'U' to N5, 'V' to N6, 'W' to SUB, 'X' to STO,
        'Y' to N1, 'Z' to N2, 'θ' to N3,
    )

    private val minus = setOf('-', '−', '–')

    fun parse(text: String): Result {
        val keys = ArrayList<CalcKey>()
        val bad = LinkedHashSet<Char>()
        var valueBefore = false        // does the last thing typed end a value? decides minus vs negative
        var i = 0
        val src = text.replace("\r\n", "\n")
        while (i < src.length) {
            val c = src[i]
            if (c == ' ' || c == '\t') { i++; continue }
            if (c in minus) {
                keys += if (valueBefore) SUB else NEG
                valueBefore = false; i++; continue
            }
            val tok = tokens.firstOrNull { src.startsWith(it.first, i) }
            if (tok != null) {
                keys += tok.second
                val t = tok.first
                valueBefore = t.last().isLetterOrDigit() && !t.endsWith("(") || t in setOf(")", "}", "]", ".", "²", "⁻¹", "π", "Ans", "pi")
                if (t == "\n") valueBefore = false
                i += t.length; continue
            }
            val up = if (c.isLowerCase() && c in 'a'..'z') c.uppercaseChar() else c
            val k = alphaKeys[up]
            if (k != null) { keys += ALPHA; keys += k; valueBefore = true; i++; continue }
            bad += c; i++
        }
        return Result(keys, bad)
    }
}
