package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ua.danyazero.obsession.blueprint.Position;

public record ConditionExpression(
        Expression condition,
        Expression left,
        Expression right,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return Stream.of(condition, left, right)
                .flatMap(part -> part.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
