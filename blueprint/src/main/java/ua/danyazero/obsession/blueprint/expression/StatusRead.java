package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.StatusFacet;

import java.util.Set;

public record StatusRead(
        String handler,
        StatusFacet facet,
        Position position
) implements StatusExpression {

    @Override
    public Set<String> reactiveRefs() {
        return Set.of(StatusExpression.ref(handler));
    }
}
