package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record StateField(
    String name,
    String type,
    Expression init
) { }