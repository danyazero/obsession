package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

public record EventAttribute(
        String htmlName,
        String jsName,
        Expression handler
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return handler.reactiveRefs();
    }
}
