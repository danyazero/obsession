package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public record Attribute(
        String htmlName,
        String jsName,
        Expression value,
        boolean presence,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }
}
