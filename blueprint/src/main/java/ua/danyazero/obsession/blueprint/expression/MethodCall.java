package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.Position;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record MethodCall(
        String name,
        HandlerExpression method,
        List<Expression> arguments,
        Position position
) implements Expression {

    public MethodCall {
        arguments = List.copyOf(arguments);
    }

    @Override
    public Set<String> reactiveRefs() {
        return Stream.concat(Stream.of(method.body()), arguments.stream())
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
