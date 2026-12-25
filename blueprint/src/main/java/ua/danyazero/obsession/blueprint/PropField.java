package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

public record PropField(
        String name,
        TypeRef type,
        boolean isCallback,
        Expression initializer
) {

    public PropField withInitializer(Expression initializer) {
        return new PropField(name, type, isCallback, initializer);
    }

    public Expression value() {
        return initializer == null ? LiteralExpression.defaultOf(type) : initializer;
    }
}
