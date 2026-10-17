package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public record TextNode(
        Expression value,
        Position position
) implements Expression {
    public boolean isStatic() {
        return value instanceof LiteralExpression;
    }

    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }
}
