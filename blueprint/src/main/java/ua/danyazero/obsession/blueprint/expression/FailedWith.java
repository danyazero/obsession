package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.StatusOwner;

import java.util.Set;

public record FailedWith(
        StatusOwner owner,
        String exception,
        Position position
) implements StatusExpression {

    @Override
    public Set<String> reactiveRefs() {
        return Set.of(owner.ref());
    }
}
