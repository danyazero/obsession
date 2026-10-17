package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public record ParenthesisExpression(
        Expression expression
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return expression.reactiveRefs();
    }

	@Override
	public Position position() {
		return expression.position();
	}
}
