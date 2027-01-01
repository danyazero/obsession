package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.Set;

public record ReturnStatement(
        Expression value,
        Position position
) implements Expression {

    public ReturnStatement(Position position) {
        this(null, position);
    }

    @Override
    public Set<String> reactiveRefs() {
        return value == null ? Set.of() : value.reactiveRefs();
    }
}
