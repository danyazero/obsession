package ua.danyazero.obsession.blueprint.expression;

import java.util.List;

public record HandlerExpression(
    List<VariableExpression> parameters,
    Expression body
) implements Expression {
}
