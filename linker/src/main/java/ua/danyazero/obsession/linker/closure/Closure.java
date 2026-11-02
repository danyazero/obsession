package ua.danyazero.obsession.linker.closure;

import ua.danyazero.obsession.blueprint.Unit;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record Closure(Map<String, Unit> units) {
    public Closure {
        units = Collections.unmodifiableMap(new LinkedHashMap<>(units));
    }
}
