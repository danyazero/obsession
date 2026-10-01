package ua.danyazero.obsession.blueprint;

public enum OperatorKind {
    ADD("+"),
    SUBTRACT("-"),
    DIVIDE("/"),
    MULTIPLY("*");

    private final String symbol;

    OperatorKind(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }

}
