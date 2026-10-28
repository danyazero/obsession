package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.expression.Expression;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record Inlined(Map<String, Expression> views, List<Problem> problems) {

    public Inlined {
        views = Collections.unmodifiableMap(new LinkedHashMap<>(views));
        problems = List.copyOf(problems);
    }

    public Expression viewOf(String qualifiedName) {
        return views.get(qualifiedName);
    }

    public boolean hasErrors() {
        return !problems.isEmpty();
    }
}
