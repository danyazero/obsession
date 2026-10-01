package ua.danyazero.obsession.analyzer;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class PropReads {
    private final Set<String> names = new LinkedHashSet<>();

    void add(String name) {
        names.add(name);
    }

    void addAll(Collection<String> names) {
        this.names.addAll(names);
    }

    boolean contains(String name) {
        return names.contains(name);
    }

    List<String> names() {
        return names.stream()
                .sorted()
                .toList();
    }
}
