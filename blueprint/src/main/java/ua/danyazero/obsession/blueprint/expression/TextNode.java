package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

public record TextNode(
        Expression value
) implements Expression {
    public boolean isStatic() {
        return value instanceof LiteralExpression;
    }

    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }
}
