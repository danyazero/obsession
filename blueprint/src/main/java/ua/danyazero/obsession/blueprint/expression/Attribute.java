package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

public record Attribute(
        String htmlName,
        String jsName,
        Expression value,
        boolean presence
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }
}
