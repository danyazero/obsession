package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record FailedWith(
        String handler,
        String exception,
        Position position
) implements StatusExpression {
}
