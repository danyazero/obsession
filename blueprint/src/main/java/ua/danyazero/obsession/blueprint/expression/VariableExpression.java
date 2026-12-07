package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;

public record VariableExpression(
        String name,
        VariableKind kind,
        Position position
) implements Expression {

    public static final String LOCAL_REF = "local:";

    public static String localRef(String name) {
        return LOCAL_REF + name;
    }

    @Override
    public Set<String> reactiveRefs() {
        return switch (kind) {
            case STATE -> Set.of("state:" + name);
            case REACTIVE_PROP -> Set.of("prop:" + name);
            case DERIVED -> Set.of(localRef(name));
            default -> Set.of();
        };
    }
}
