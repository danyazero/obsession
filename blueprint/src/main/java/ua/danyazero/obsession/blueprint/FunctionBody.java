package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.List;

public record FunctionBody(
        List<VariableExpression> parameters,
        BlockExpression body,
        Position position
) {

    public FunctionBody {
        parameters = List.copyOf(parameters);
    }
}
