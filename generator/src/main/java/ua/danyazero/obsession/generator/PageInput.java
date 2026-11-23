package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.generator.js.JsBundle;
import ua.danyazero.obsession.generator.js.RuntimeManifest;

import java.util.List;

public record PageInput(
        String page,
        RuntimeManifest runtime,
        List<JsBundle.Component> closure
) {

    public PageInput {
        closure = List.copyOf(closure);
    }
}
