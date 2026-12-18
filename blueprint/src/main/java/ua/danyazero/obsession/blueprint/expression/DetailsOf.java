package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record DetailsOf(
        String handler,
        String exception,
        String details,
        Position position
) implements StatusExpression {
}
