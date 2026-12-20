package com.au12.graphti.core

/**
 * The calculator's 50 keys and where each sits in the keypad matrix (group, bit).
 * The id is what theme files use to bind a drawn key to a real one.
 */
enum class CalcKey(val id: String, val group: Int, val bit: Int) {
    DOWN("down", 0, 0), LEFT("left", 0, 1), RIGHT("right", 0, 2), UP("up", 0, 3),
    ENTER("enter", 1, 0), ADD("add", 1, 1), SUB("sub", 1, 2), MUL("mul", 1, 3), DIV("div", 1, 4), POW("pow", 1, 5), CLEAR("clear", 1, 6),
    NEG("neg", 2, 0), N3("3", 2, 1), N6("6", 2, 2), N9("9", 2, 3), RPAREN("rparen", 2, 4), TAN("tan", 2, 5), VARS("vars", 2, 6),
    DOT("dot", 3, 0), N2("2", 3, 1), N5("5", 3, 2), N8("8", 3, 3), LPAREN("lparen", 3, 4), COS("cos", 3, 5), PRGM("prgm", 3, 6), STAT("stat", 3, 7),
    N0("0", 4, 0), N1("1", 4, 1), N4("4", 4, 2), N7("7", 4, 3), COMMA("comma", 4, 4), SIN("sin", 4, 5), APPS("apps", 4, 6), XT("xt", 4, 7),
    ON("on", 5, 0), STO("sto", 5, 1), LN("ln", 5, 2), LOG("log", 5, 3), SQ("sq", 5, 4), INV("inv", 5, 5), MATH("math", 5, 6), ALPHA("alpha", 5, 7),
    GRAPH("graph", 6, 0), TRACE("trace", 6, 1), ZOOM("zoom", 6, 2), WINDOW("window", 6, 3), YEQ("y=", 6, 4), SECOND("2nd", 6, 5), MODE("mode", 6, 6), DEL("del", 6, 7);

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): CalcKey? = byId[id]
    }
}
