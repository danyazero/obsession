package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record IfStatement(
        Expression condition,
        Expression then,
        Expression otherwise,
        Position position
) implements Expression {

    @Override
    public Set<String> reactiveRefs() {
        return Stream.of(condition, then, otherwise)
                .filter(Objects::nonNull)
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
