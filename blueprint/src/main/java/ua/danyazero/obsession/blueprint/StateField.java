package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

public record StateField(
    String name,
    TypeRef type,
    Expression initializer
) {

    public Expression value() {
        return initializer == null ? LiteralExpression.defaultOf(type) : initializer;
    }
}
