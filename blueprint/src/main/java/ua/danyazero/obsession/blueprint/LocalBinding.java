package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record LocalBinding(
        String name,
        String type,
        Expression value,
        Position position
) { }
