package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;

public record VariableExpression(
        String name,
        VariableKind kind,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return switch (kind) {
            case STATE -> Set.of("state:" + name);
            case REACTIVE_PROP -> Set.of("prop:" + name);
            default -> Set.of();
        };
    }
}
