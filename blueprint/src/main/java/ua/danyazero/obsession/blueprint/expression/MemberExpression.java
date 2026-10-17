package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public record MemberExpression(
        String member,
        Expression of,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return of.reactiveRefs();
    }
}
