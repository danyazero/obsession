package ua.danyazero.obsession.blueprint.expression;

import java.util.List;

public record BlockExpression(
    List<Expression> statements
) implements Expression { }