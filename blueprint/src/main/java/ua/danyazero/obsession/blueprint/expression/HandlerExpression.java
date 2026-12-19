package ua.danyazero.obsession.blueprint.expression;

import java.util.List;

import ua.danyazero.obsession.blueprint.Position;

public record HandlerExpression(
    String name,
    List<VariableExpression> parameters,
    Expression body,
    Position position
) implements Expression {
}
