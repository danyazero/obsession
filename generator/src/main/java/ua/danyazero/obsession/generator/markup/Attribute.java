package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.expression.Expression;

public record Attribute(
        String name,
        Expression value,
        AttributeKind kind
) implements Op { }
