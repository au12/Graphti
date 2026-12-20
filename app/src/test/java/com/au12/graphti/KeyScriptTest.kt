package com.au12.graphti

import com.au12.graphti.core.CalcKey.*
import com.au12.graphti.core.KeyScript
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyScriptTest {
    private fun keys(s: String) = KeyScript.parse(s).keys

    @Test fun digitsAndOperators() = assertEquals(listOf(N1, N2, ADD, N3, MUL, N4, DIV, N5, POW, N2), keys("12+3*4/5^2"))
    @Test fun minusOrNegative() {
        assertEquals(listOf(NEG, N3, SUB, N2), keys("-3-2"))
        assertEquals(listOf(LPAREN, NEG, N1, RPAREN, SUB, NEG, N2), keys("(-1)--2"))
        assertEquals(listOf(N2, MUL, NEG, N4), keys("2*−4"))
    }
    @Test fun functionsUseTheirKeys() {
        assertEquals(listOf(SIN, N3, N0, RPAREN), keys("sin(30)"))
        assertEquals(listOf(SECOND, SIN, DOT, N5, RPAREN), keys("sin⁻¹(.5)"))
        assertEquals(listOf(SECOND, SQ, N2, RPAREN), keys("sqrt(2)"))
        assertEquals(listOf(SECOND, LN, N1, RPAREN), keys("e^(1)"))
        assertEquals(listOf(SECOND, POW, MUL, N2), keys("π*2"))
    }
    @Test fun lettersAreAlpha() {
        assertEquals(listOf(ALPHA, MATH, ADD, ALPHA, APPS), keys("A+B"))
        assertEquals(listOf(N5, STO, ALPHA, STO), keys("5→X"))
        assertEquals(listOf(XT, SQ), keys("x²"))
    }
    @Test fun ansAndNewline() = assertEquals(listOf(SECOND, NEG, SUB, N1, ENTER), keys("Ans-1\n"))
    @Test fun spacesAreSkipped() = assertEquals(listOf(N1, ADD, N1), keys(" 1 + 1 "))
    @Test fun unknownCharactersAreReported() = assertEquals(setOf('@', '#'), KeyScript.parse("1@2#").unsupported)
}
