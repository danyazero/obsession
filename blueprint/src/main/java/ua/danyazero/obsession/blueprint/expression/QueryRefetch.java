package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record QueryRefetch(
        String query,
        Position position
) implements QueryExpression {
}
