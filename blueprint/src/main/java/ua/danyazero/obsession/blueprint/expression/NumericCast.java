package ua.danyazero.obsession.blueprint.expression;

import java.util.Set;

import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.Position;

public record NumericCast(
        NumericType from,
        NumericType to,
        Expression value,
        Position position
) implements Expression {
    @Override
    public Set<String> reactiveRefs() {
        return value.reactiveRefs();
    }
}
