package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.StatusFacet;
import ua.danyazero.obsession.blueprint.StatusOwner;

import java.util.Set;

public record StatusRead(
        StatusOwner owner,
        StatusFacet facet,
        Position position
) implements StatusExpression {

    @Override
    public Set<String> reactiveRefs() {
        return Set.of(owner.ref());
    }
}
