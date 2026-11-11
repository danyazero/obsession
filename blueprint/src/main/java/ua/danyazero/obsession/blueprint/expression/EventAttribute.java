package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public record EventAttribute(
        String htmlName,
        String jsName,
        boolean delegated,
        Expression handler,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return handler.reactiveRefs();
    }
}
