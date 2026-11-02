package ua.danyazero.obsession.linker.inline;

import ua.danyazero.obsession.blueprint.expression.Expression;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record Inlined(Map<String, Expression> views) {

    public Inlined {
        views = Collections.unmodifiableMap(new LinkedHashMap<>(views));
    }

    public Expression viewOf(String qualifiedName) {
        return views.get(qualifiedName);
    }
}
