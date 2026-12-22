package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.StandardFunction;
import ua.danyazero.obsession.blueprint.Position;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record StandardCall(
        StandardFunction function,
        List<Expression> arguments,
        Position position
) implements Expression {

    public StandardCall {
        arguments = List.copyOf(arguments);
        if (arguments.size() != function.arity()) {
            throw new IllegalArgumentException(function + " takes " + function.arity() + " arguments, but it has " + arguments);
        }
    }

    @Override
    public Set<String> reactiveRefs() {
        return arguments.stream()
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
