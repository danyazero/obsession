package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record IfStatement(
        Expression condition,
        Expression then,
        Expression otherwise,
        Position position
) implements Expression { }
