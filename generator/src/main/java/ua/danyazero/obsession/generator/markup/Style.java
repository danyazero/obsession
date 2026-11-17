package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.blueprint.expression.Expression;

public record Style(
        String name,
        Expression value
) implements Op { }
