package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

public record ErrorExpression()
        implements Expression {

	@Override
	public Position position() {
		return Position.NONE;
	}
            
}
