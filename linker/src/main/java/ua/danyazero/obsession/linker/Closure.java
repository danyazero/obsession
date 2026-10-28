package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record Closure(Map<String, Unit> units, List<Problem> problems) {
    public Closure {
        units = Collections.unmodifiableMap(new LinkedHashMap<>(units));
        problems = List.copyOf(problems);
    }

    public boolean hasErrors() {
        return !problems.isEmpty();
    }
}
