package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.generator.js.RuntimeManifest;

import java.util.List;

public record Page(
        Component page,
        RuntimeManifest manifest,
        List<Component> closure,
        List<ComponentBlueprint> blueprints
) {

    public Page {
        closure = List.copyOf(closure);
        blueprints = List.copyOf(blueprints);
    }
}
