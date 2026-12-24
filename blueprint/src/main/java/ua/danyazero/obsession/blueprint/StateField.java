package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

public record StateField(
    String name,
    TypeRef type,
    Expression init
) { }