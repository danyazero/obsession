package ua.danyazero.obsession.blueprint;

import java.util.List;

public record Loader(String name, List<String> dependencies) {

    public Loader {
        dependencies = List.copyOf(dependencies);
    }
}
