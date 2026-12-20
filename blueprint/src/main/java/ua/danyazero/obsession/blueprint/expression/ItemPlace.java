package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefFacet;

import java.util.List;
import java.util.Set;

public record ItemPlace(
        Expression ref,
        List<String> path,
        Position position
) implements Expression {

    public ItemPlace {
        path = List.copyOf(path);
    }

    public Expression read() {
        Expression read = new RefRead(ref, RefFacet.VALUE, position);
        for (var component : path) {
            read = new MemberExpression(component, read, position);
        }

        return read;
    }

    @Override
    public Set<String> reactiveRefs() {
        return read().reactiveRefs();
    }
}
