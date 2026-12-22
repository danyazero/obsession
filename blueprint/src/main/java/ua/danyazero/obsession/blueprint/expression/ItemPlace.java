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
        return path.isEmpty()
                ? holder(0)
                : new MemberExpression(path.getLast(), holder(path.size() - 1), position);
    }

    public Expression holder(int depth) {
        Expression holder = new RefRead(ref, RefFacet.VALUE, position);
        for (var component : path.subList(0, depth)) {
            holder = new NonNull(new MemberExpression(component, holder, position));
        }

        return holder;
    }

    @Override
    public Set<String> reactiveRefs() {
        return read().reactiveRefs();
    }
}
