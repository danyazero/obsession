package ua.danyazero.obsession.blueprint.expression;

public sealed interface StatusExpression extends Expression
        permits StatusRead, FailedWith, DetailsOf, ClearError {

    String handler();

    static String ref(String handler) {
        return "status:" + handler;
    }
}
