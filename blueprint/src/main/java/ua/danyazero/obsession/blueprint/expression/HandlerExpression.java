package ua.danyazero.obsession.blueprint.expression;

import java.util.List;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.type.TypeRef;

public record HandlerExpression(
    String name,
    TypeRef type,
    List<VariableExpression> parameters,
    Expression body,
    Position position
) implements Expression {

    public HandlerExpression(String name, List<VariableExpression> parameters, Expression body, Position position) {
        this(name, null, parameters, body, position);
    }

    public HandlerExpression withBody(Expression body) {
        return new HandlerExpression(name, type, parameters, body, position);
    }
}
