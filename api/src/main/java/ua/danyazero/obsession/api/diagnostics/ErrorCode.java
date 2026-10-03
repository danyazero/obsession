package ua.danyazero.obsession.api.diagnostics;

public enum ErrorCode {
    VALUE_UNSUPPORTED(
            "%s cannot be written where a value is expected. A value may be a literal, a field or local read, "
            + "an kind, a ternary, a record accessor, or a call from the supported set."),

    VALUE_OPERATOR_UNSUPPORTED(
            "The '%s' kind is outside the subset of Java that a component may contain. A component's code is "
            + "compiled to Java and to JavaScript from the same source, and JavaScript coerces the operands of a "
            + "bitwise or shift kind to a signed 32-bit integer, so over a 'long' the two would disagree. "
            + "Rewrite the expression without it."),

    VALUE_LITERAL_UNSUPPORTED(
            "A literal of type '%s' is outside the subset of Java a component may contain. A literal may be a "
            + "String, an int, a long, a float, a double, a boolean, or null."),

    VALUE_STATIC_FIELD_NOT_CONSTANT(
            "Static field '%s' is not a compile-time constant, so it cannot be read here. A component's code is "
            + "compiled, not executed, so it can only read @State fields, props, its own instance fields "
            + "(on the server only), and constants such as a 'static final int' or 'static final String'."),

    VALUE_PROP_ASSIGNED(
            "Prop '%s' cannot be assigned: it belongs to the parent, and the component only reads the value its "
            + "constructor was given. Make it a @State field seeded from the constructor, or, to change the "
            + "parent's value, take a callback prop that assigns the parent's own @State."),

    VIEW_CHILD_UNSUPPORTED(
            "An element cannot take a child of type '%s'. A child is written inline where the view is written: "
            + "an element, a component, Text.of(...), a ternary of those, or a "
            + "list.stream().map(...).toList() pipeline. Nothing here is executed, so a child cannot be "
            + "computed by a call."),

    VIEW_ATTRIBUTE_UNSUPPORTED(
            "'%s' is not an attribute. Inside an attribute lambda only the builder's own attribute methods may be "
            + "called. Each one is declared with @AttributeDetails, so an attribute the framework does not have yet "
            + "can be added by declaring one more annotated method."),

    VIEW_ATTRIBUTES_NOT_A_CHAIN(
            "An element's attributes must be written as one chain of attribute calls, such as "
            + "it.cls(\"card\").onClick(this::save). Nothing here is executed, so the lambda holds no "
            + "statements and computes no values."),;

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
