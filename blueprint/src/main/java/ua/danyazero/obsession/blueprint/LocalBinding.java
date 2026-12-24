package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

public record LocalBinding(
        String name,
        TypeRef type,
        TypeRef valueType,
        Expression value,
        Position position
) { }
