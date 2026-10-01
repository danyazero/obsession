package ua.danyazero.obsession.blueprint;

import com.sun.source.tree.Tree;

public enum BinaryOperator {
    ADD("+"),
    SUBTRACT("-"),
    DIVIDE("/"),
    MULTIPLY("*");

    private final String symbol;

    BinaryOperator(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }

}
