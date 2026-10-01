package ua.danyazero.obsession.api.diagnostics;

public enum ErrorCode {
    VALUE_UNSUPPORTED(
            "%s cannot be written where a value is expected. A value may be a literal, a field or local read, "
            + "an operator, a ternary, a record accessor, or a call from the supported set."),

    VALUE_OPERATOR_UNSUPPORTED(
            "The '%s' operator is outside the subset of Java that a component may contain. A component's code is "
            + "compiled to Java and to JavaScript from the same source, and JavaScript coerces the operands of a "
            + "bitwise or shift operator to a signed 32-bit integer, so over a 'long' the two would disagree. "
            + "Rewrite the expression without it."),

    VALUE_LITERAL_UNSUPPORTED(
            "A literal of type '%s' is outside the subset of Java a component may contain. A literal may be a "
            + "String, an int, a long, a float, a double, a boolean, or null.");

    ErrorCode(String template) {
        this.template = template;
    }

    private final String template;

    public String id() {
        return "OBS-" + name().replace('_', '-');
    }

    public String format(Object... args) {
        return id() + ": " + template.formatted(args);
    }
}
