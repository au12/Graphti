package com.au12.graphti.theme

/** What TalkBack says for each key, built from the legends printed on it. */
object KeySpeech {
    private val WORDS = mapOf(
        "y=" to "y equals", "2nd" to "second", "X,T,θ,n" to "X T theta n", "del" to "delete", "ins" to "insert",
        "^" to "caret, power", "x²" to "x squared", "√" to "square root", "10ˣ" to "ten to the x", "eˣ" to "e to the x",
        "x⁻¹" to "x inverse", "sin⁻¹" to "inverse sine", "cos⁻¹" to "inverse cosine", "tan⁻¹" to "inverse tangent",
        "sin" to "sine", "cos" to "cosine", "tan" to "tangent", "ln" to "natural log", "π" to "pi",
        "(" to "open parenthesis", ")" to "close parenthesis", "{" to "open brace", "}" to "close brace",
        "[" to "open bracket", "]" to "close bracket", "÷" to "divide", "×" to "times", "−" to "minus", "-" to "minus",
        "+" to "plus", "(−)" to "negative", "(-)" to "negative", "," to "comma", "." to "decimal point",
        "sto→" to "store", "rcl" to "recall", "EE" to "E E, times ten to the", "θ" to "theta", "?" to "question mark",
        ":" to "colon", "\"" to "quote", "␣" to "space", "ans" to "answer", "prgm" to "program", "vars" to "variables",
        "tblset" to "table setup", "distr" to "distributions", "stat" to "statistics", "mem" to "memory",
        "A-lock" to "alpha lock", "i" to "i, imaginary",
    )
    private val ARROWS = mapOf("left" to "left arrow", "right" to "right arrow", "up" to "up arrow", "down" to "down arrow")

    fun word(legend: String): String = WORDS[legend] ?: legend

    /** For example "sine. second: inverse sine. alpha: E". */
    fun describe(k: ThemeKey): String {
        ARROWS[k.key]?.let { if (k.label.isBlank()) return it }
        val main = k.label.ifBlank { k.key }
        return buildString {
            append(word(main))
            if (k.second.isNotBlank()) append(". second: ").append(word(k.second))
            if (k.alpha.isNotBlank()) append(". alpha: ").append(word(k.alpha))
        }
    }
}
