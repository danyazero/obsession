package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.Set;

public record DetailsOf(
        String handler,
        String exception,
        TypeRef details,
        Position position
) implements StatusExpression {

    @Override
    public Set<String> reactiveRefs() {
        return Set.of(StatusExpression.ref(handler));
    }
}
