package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.Set;

public record DetailsOf(
        String handler,
        String exception,
        String details,
        Position position
) implements StatusExpression {

    @Override
    public Set<String> reactiveRefs() {
        return Set.of(StatusExpression.ref(handler));
    }
}
