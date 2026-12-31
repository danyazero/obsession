package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.Set;

public record ListSnapshot(
        Expression list,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return list.reactiveRefs();
    }
}
