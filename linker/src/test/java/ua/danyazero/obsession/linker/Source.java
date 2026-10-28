package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.Unit;

import java.util.HashMap;
import java.util.Map;

public class Source implements UnitSource {
    final Map<String, Unit> found = new HashMap<>();
    final Map<String, String> broken = new HashMap<>();

    Source broken(String name, String reason) {
        broken.put(name, reason);
        return this;
    }

    @Override
    public Lookup find(String qualifiedName) {
        if (broken.containsKey(qualifiedName)) return new Lookup.Broken(broken.get(qualifiedName));
        var unit = found.get(qualifiedName);

        return unit == null ? new Lookup.Missing() : new Lookup.Found(unit);
    }
}
