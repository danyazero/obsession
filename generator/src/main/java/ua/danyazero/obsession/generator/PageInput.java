package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.generator.js.RuntimeManifest;

import java.util.List;

public record PageInput(
        Component page,
        RuntimeManifest manifest,
        List<Component> closure
) {

    public PageInput {
        closure = List.copyOf(closure);
    }
}
