package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.Position;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record BinaryExpression(
        Expression left,
        BinaryOperator kind,
        Expression right,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return Stream.concat(left.reactiveRefs().stream(), right.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
