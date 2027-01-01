package ua.danyazero.obsession.blueprint.expression;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import ua.danyazero.obsession.blueprint.Position;

public record BlockExpression(
    List<Expression> statements,
    Position position
) implements Expression {

    @Override
    public Set<String> reactiveRefs() {
        return statements.stream()
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
