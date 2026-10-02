package ua.danyazero.obsession.blueprint;

public enum UnaryOperator {
    NOT("!"),
    NEGATE("-"),
    PREFIX_INCREMENT("++"),
    PREFIX_DECREMENT("--"),
    POSTFIX_INCREMENT("++"),
    POSTFIX_DECREMENT("--");

    private final String symbol;

    UnaryOperator(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }
}
