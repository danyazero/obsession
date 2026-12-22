package ua.danyazero.obsession.blueprint;

public enum StandardFunction {
    STRING_LENGTH(1),
    STRING_IS_EMPTY(1),
    STRING_CONTAINS(2),
    STRING_STARTS_WITH(2),
    STRING_ENDS_WITH(2),
    STRING_TRIM(1),
    STRING_STRIP(1),
    STRING_IS_BLANK(1),
    STRING_TO_UPPER_CASE(1),
    STRING_TO_LOWER_CASE(1),
    STRING_EQUALS_IGNORE_CASE(2),
    EQUALS(2);

    private final int arity;

    StandardFunction(int arity) {
        this.arity = arity;
    }

    public int arity() {
        return arity;
    }
}
