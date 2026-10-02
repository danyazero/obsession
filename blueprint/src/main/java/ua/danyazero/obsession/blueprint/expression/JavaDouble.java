package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

public record JavaDouble(
        Expression value
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }
}
