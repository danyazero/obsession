package ua.danyazero.obsession.blueprint.expression;

import java.util.List;

import ua.danyazero.obsession.blueprint.Position;

public record BlockExpression(
    List<Expression> statements,
    Position position
) implements Expression { }