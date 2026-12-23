package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.Position;

public record ArithmeticResult(
        NumericType type,
        Expression value
) implements Expression {
    public ArithmeticResult {
        if (type != NumericType.INT) {
            throw new IllegalArgumentException("Only the result of an int operator differs between Java and the browser, but the type is " + type);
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
