package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record ClearError(
        String handler,
        Position position
) implements StatusExpression {
}
