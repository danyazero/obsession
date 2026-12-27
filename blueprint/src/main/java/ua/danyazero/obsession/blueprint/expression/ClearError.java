package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.StatusOwner;

public record ClearError(
        StatusOwner owner,
        Position position
) implements StatusExpression {
}
