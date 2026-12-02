package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record ListValue(
        List<Expression> items,
        Position position
) implements Expression {

    public ListValue {
        items = List.copyOf(items);
    }

    @Override
    public Set<String> reactiveRefs() {
        return items.stream()
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
