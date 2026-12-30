package ua.danyazero.obsession.blueprint.expression;

import ua.danyazero.obsession.blueprint.JsExport;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public sealed interface JsCall extends Expression permits ClientCall, IsomorphicCall {

    JsExport function();

    List<Expression> arguments();

    @Override
    default Set<String> reactiveRefs() {
        return arguments().stream()
                .flatMap(it -> it.reactiveRefs().stream())
                .collect(Collectors.toUnmodifiableSet());
    }
}
