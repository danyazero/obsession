package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.Set;

public record FailedWith(
        String handler,
        String exception,
        Position position
) implements StatusExpression {

    @Override
    public Set<String> reactiveRefs() {
        return Set.of(StatusExpression.ref(handler));
    }
}
