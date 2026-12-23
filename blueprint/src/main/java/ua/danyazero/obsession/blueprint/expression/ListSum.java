package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.Position;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record ListSum(
        Expression list,
        VariableExpression item,
        Expression value,
        NumericType type,
        Position position
) implements Expression {

    public ListSum {
        if (type != NumericType.INT && type != NumericType.DOUBLE) {
            throw new IllegalArgumentException("A list sums an int or a double, but the type is " + type);
        }
    }

    @Override
    public Set<String> reactiveRefs() {
        return Stream.concat(list.reactiveRefs().stream(), value.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
