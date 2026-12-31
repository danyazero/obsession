package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.Position;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record WidgetMount(
        JsExport function,
        List<Expression> arguments,
        String widget,
        Position position
) implements Expression {

    public WidgetMount {
        arguments = List.copyOf(arguments);
    }

    @Override
    public Set<String> reactiveRefs() {
        return arguments.stream()
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
