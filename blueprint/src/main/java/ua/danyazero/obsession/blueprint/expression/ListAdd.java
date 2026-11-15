package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record ListAdd(
        Expression list,
        Expression value,
        Position position
) implements Expression { }
