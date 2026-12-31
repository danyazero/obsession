package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record WidgetCall(
        Expression widget,
        String method,
        List<Expression> arguments,
        Position position
) implements Expression {

    public WidgetCall {
        arguments = List.copyOf(arguments);
    }

    @Override
    public Set<String> reactiveRefs() {
        return Stream.concat(Stream.of(widget), arguments.stream())
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
