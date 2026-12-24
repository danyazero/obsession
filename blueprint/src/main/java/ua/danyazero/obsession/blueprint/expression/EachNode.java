package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record EachNode(
        Expression source,
        VariableExpression item,
        TypeRef itemType,
        Expression body,
        ListKey key,
        Position position
) implements Expression {

    public Set<String> itemReads() {
        var ownItem = ownItem();

        return body.reactiveRefs().stream()
                .filter(it -> it.startsWith(ownItem))
                .map(it -> it.substring(ownItem.length()))
                .collect(Collectors.toUnmodifiableSet());
    }

    private String ownItem() {
        return item.ref() + "#";
    }

    @Override
    public Set<String> reactiveRefs() {
        var ownItem = ownItem();

        return Stream.of(source, body)
                .flatMap(it -> it.reactiveRefs().stream())
                .filter(it -> !it.startsWith(ownItem))
                .collect(Collectors.toUnmodifiableSet());
    }
}
