package ua.danyazero.obsession.linker.id;


import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record Ids(Map<String, String> byName) {

    public Ids {
        byName = Collections.unmodifiableMap(new LinkedHashMap<>(byName));
    }

    public String of(String qualifiedName) {
        return byName.get(qualifiedName);
    }
}
