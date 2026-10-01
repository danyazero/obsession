package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

public record ParenthesisExpression(
        Expression expression
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return expression.reactiveRefs();
    }
}
