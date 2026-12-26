package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.Position;

public record ArithmeticResult(
        NumericType type,
        Expression value
) implements Expression {
    public ArithmeticResult {
        if (type == NumericType.LONG || type == NumericType.DOUBLE) {
            throw new IllegalArgumentException("Java narrows only the result of an int, a short, a byte or a float, but the type is " + type);
        }
    }

    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }

    @Override
    public Position position() {
        return value.position();
    }
}
