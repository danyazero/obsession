package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.Position;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record EachNode(
        Expression source,
        VariableExpression item,
        String itemType,
        Expression body,
        ListKey key,
        Expression empty,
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
        return RefRead.itemRef(item.name()) + "#";
    }

    public EachNode withEmpty(Expression empty) {
        return new EachNode(source, item, itemType, body, key, empty, position);
    }

    public boolean hasEmpty() {
        return empty != null;
    }

    @Override
    public Set<String> reactiveRefs() {
        var ownItem = RefRead.itemRef(item.name()) + "#";

        return Stream.of(source, body, empty)
                .filter(Objects::nonNull)
                .flatMap(it -> it.reactiveRefs().stream())
                .filter(it -> !it.startsWith(ownItem))
                .collect(Collectors.toUnmodifiableSet());
    }
}
