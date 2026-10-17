package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;

public record LiteralExpression(
        Object value,
        LiteralKind kind,
        Position position
) implements Expression { }
