package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.LookupResult;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.UnitLookup;

import java.util.HashMap;
import java.util.Map;

public class Source implements UnitLookup {
    final Map<String, Unit> found = new HashMap<>();
    final Map<String, String> broken = new HashMap<>();

    public Source broken(String name, String reason) {
        broken.put(name, reason);
        return this;
    }

    @Override
    public LookupResult find(String qualifiedName) {
        if (broken.containsKey(qualifiedName)) return new LookupResult.Broken(broken.get(qualifiedName));
        var unit = found.get(qualifiedName);

        return unit == null ? new LookupResult.Missing() : new LookupResult.Found(unit);
    }
}
