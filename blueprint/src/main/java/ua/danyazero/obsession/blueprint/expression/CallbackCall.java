package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.List;

public record CallbackCall(
        Expression callback,
        List<Expression> arguments,
        Position position
) implements Expression {

    public CallbackCall {
        arguments = List.copyOf(arguments);
    }
}
