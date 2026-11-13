package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefActionKind;

import java.util.List;

public record RefAction(
        Expression ref,
        RefActionKind kind,
        List<FieldValue> changes,
        Expression value,
        Position position
) implements Expression {

    public RefAction {
        changes = List.copyOf(changes);

        var fits = switch (kind) {
            case PATCH -> !changes.isEmpty() && value == null;
            case REPLACE -> changes.isEmpty() && value != null;
            case REMOVE -> changes.isEmpty() && value == null;
        };

        if (!fits) {
            throw new IllegalArgumentException("A " + kind + " action cannot have " + changes.size() + " changes and the value " + value);
        }
    }

    public static RefAction patch(Expression ref, List<FieldValue> changes, Position position) {
        return new RefAction(ref, RefActionKind.PATCH, changes, null, position);
    }

    public static RefAction replace(Expression ref, Expression value, Position position) {
        return new RefAction(ref, RefActionKind.REPLACE, List.of(), value, position);
    }

    public static RefAction remove(Expression ref, Position position) {
        return new RefAction(ref, RefActionKind.REMOVE, List.of(), null, position);
    }
}
