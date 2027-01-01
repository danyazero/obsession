package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.FunctionBody;
import ua.danyazero.obsession.blueprint.Position;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record FunctionCall(
        String owner,
        String name,
        boolean isStatic,
        FunctionBody function,
        List<Expression> arguments,
        Position position
) implements Expression {

    public static final String RECEIVER = "this";

    public FunctionCall {
        arguments = List.copyOf(arguments);
        if (arguments.size() != function.parameters().size()) {
            throw new IllegalArgumentException(owner + "." + name + " takes " + function.parameters().size() + " arguments, but it has " + arguments);
        }
    }

    @Override
    public Set<String> reactiveRefs() {
        return arguments.stream()
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
