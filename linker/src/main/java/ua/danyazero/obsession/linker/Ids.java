package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.diagnostics.Problem;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record Ids(Map<String, String> byName, List<Problem> problems) {

    public Ids {
        byName = Collections.unmodifiableMap(new LinkedHashMap<>(byName));
        problems = List.copyOf(problems);
    }

    public String of(String qualifiedName) {
        return byName.get(qualifiedName);
    }

    public boolean hasErrors() {
        return !problems.isEmpty();
    }
}
