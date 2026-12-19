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

    public static String itemRef(String name) {
        return "item:" + name;
    }

    public String ref() {
        return switch (kind) {
            case STATE -> "state:" + name;
            case PROP, REACTIVE_PROP -> "prop:" + name;
            case BOUND -> "bound:" + name;
            case FIELD -> "field:" + name;
            case LOCAL -> "parameter:" + name;
            case EVENT -> "event:" + name;
            case LOOP_ITEM -> itemRef(name);
            case DERIVED -> localRef(name);
        };
    }

    @Override
    public Set<String> reactiveRefs() {
        return switch (kind) {
            case STATE, REACTIVE_PROP, BOUND, DERIVED -> Set.of(ref());
            case PROP, FIELD, LOCAL, EVENT, LOOP_ITEM -> Set.of();
        };
    }
}
