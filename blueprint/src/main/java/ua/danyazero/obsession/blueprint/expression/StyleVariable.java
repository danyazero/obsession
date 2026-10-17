package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.Position;

public record StyleVariable(
        String name,
        Expression value
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }

	@Override
	public Position position() {
		return value.position();
	}
}
