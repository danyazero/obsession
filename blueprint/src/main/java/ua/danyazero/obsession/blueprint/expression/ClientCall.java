package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.Position;

import java.util.List;

public record ClientCall(
        JsExport function,
        List<Expression> arguments,
        Position position
) implements JsCall {

    public ClientCall {
        arguments = List.copyOf(arguments);
    }
}
