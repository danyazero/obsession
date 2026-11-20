package ua.danyazero.obsession.generator.js;

import java.util.HashSet;
import java.util.Set;

public class Imports {

    private final RuntimeManifest manifest;
    private final Set<String> used = new HashSet<>();

    public Imports(RuntimeManifest manifest) {
        this.manifest = manifest;
    }

    public String runtime(String name) {
        var export = manifest.export(name).orElseThrow(() -> new IllegalArgumentException("The generator prints '" + name + "', but the runtime manifest " + manifest.file() + " does not export it"));
        used.add(name);

        return export.alias();
    }

    public void print(JsWriter js) {
        if (used.isEmpty()) return;

        var exports = manifest.exports().stream()
                .filter(it -> used.contains(it.name()))
                .toList();

        js.open("import {");
        for (int i = 0; i < exports.size(); i++) {
            var export = exports.get(i);
            var delimiter = i < exports.size() - 1 ? "," : "";
            js.line(export.name() + " as " + export.alias() + delimiter);
        }
        js.close("} from " + JsWriter.string("./" + manifest.file()) + ";");
    }
}
