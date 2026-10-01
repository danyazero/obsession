package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record AssignmentExpression(
        Expression over,
        Expression expression
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return Stream.concat(over.reactiveRefs().stream(), expression.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
