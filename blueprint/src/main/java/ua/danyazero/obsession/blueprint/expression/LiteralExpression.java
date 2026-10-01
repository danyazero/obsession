package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.LiteralKind;

public record LiteralExpression(
        Object value,
        LiteralKind kind
) implements Expression { }
