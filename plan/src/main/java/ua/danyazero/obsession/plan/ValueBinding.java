package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;

public sealed interface ValueBinding extends Binding permits AttributeBinding, StyleBinding, TextContentBinding {

    Expression value();

    default boolean reactive() {
        return value().isReactive();
    }
}
