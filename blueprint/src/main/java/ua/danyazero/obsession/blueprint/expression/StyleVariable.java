package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

public record StyleVariable(
        String name,
        Expression value
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }
}
