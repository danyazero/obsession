package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record Text(
        Expression value
) implements Op { }
