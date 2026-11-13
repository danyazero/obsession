package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record RefRead(
        Expression ref,
        RefFacet facet,
        Position position
) implements Expression {

    public static String itemRef(String item) {
        return "item:" + item;
    }

    @Override
    public Set<String> reactiveRefs() {
        return owner()
                .map(it -> it + "#" + facet.dependency())
                .collect(Collectors.toUnmodifiableSet());
    }

    private Stream<String> owner() {
        if (ref instanceof VariableExpression variable && variable.kind() == VariableKind.LOOP_ITEM) {
            return Stream.of(itemRef(variable.name()));
        }

        return ref.reactiveRefs().stream();
    }
}
