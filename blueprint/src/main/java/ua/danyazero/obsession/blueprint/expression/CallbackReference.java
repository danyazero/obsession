package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record CallbackReference(
        Expression callback,
        String method,
        Position position
) implements Expression { }
