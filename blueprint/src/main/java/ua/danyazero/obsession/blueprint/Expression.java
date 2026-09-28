package ua.danyazero.obsession.blueprint;

import java.util.Set;

public sealed interface Expression
        permits ErrorExpression {

    Expression ERROR = new ErrorExpression();

    default boolean isError() {
        return this instanceof ErrorExpression;
    }

    default Set<String> reactiveRefs() {
        return Set.of();
    }

    default boolean isReactive() {
        return !reactiveRefs().isEmpty();
    }

}
