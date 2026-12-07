package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record LocalBinding(
        String name,
        Expression value,
        Position position
) { }
