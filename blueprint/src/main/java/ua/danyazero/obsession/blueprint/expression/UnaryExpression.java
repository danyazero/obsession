package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.UnaryOperator;

import java.util.Set;

public record UnaryExpression(
        UnaryOperator operator,
        Expression operand,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return operand.reactiveRefs();
    }
}
