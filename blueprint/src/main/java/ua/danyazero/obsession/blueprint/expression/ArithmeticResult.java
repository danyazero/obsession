package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.Position;

public record ArithmeticResult(
        NumericType type,
        Expression value
) implements Expression {
    public ArithmeticResult {
        if (type != NumericType.INT && type != NumericType.SHORT && type != NumericType.BYTE) {
            throw new IllegalArgumentException("Java wraps only an int, a short or a byte to its bits, but the type is " + type);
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
