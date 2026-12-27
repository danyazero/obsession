package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.Set;

public record QueryData(
        String query,
        Position position
) implements QueryExpression {

    @Override
    public Set<String> reactiveRefs() {
        return Set.of("query:" + query + "#data");
    }
}
