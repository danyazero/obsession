package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

public record MemberExpression(
        String member,
        Expression of
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return of.reactiveRefs();
    }
}
