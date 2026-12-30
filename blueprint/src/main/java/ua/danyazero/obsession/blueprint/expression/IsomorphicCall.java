package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.Position;

import java.util.List;

public record IsomorphicCall(
        JsExport function,
        String owner,
        String method,
        List<Expression> arguments,
        Position position
) implements JsCall {

    public IsomorphicCall {
        arguments = List.copyOf(arguments);
    }
}
