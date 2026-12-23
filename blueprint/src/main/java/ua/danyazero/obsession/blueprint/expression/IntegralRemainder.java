package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ua.danyazero.obsession.blueprint.Position;

public record IntegralRemainder(
        Expression left,
        Expression right,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return Stream.concat(left.reactiveRefs().stream(), right.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
