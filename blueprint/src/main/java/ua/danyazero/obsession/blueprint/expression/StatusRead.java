package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.StatusFacet;

public record StatusRead(
        String handler,
        StatusFacet facet,
        Position position
) implements StatusExpression {
}
