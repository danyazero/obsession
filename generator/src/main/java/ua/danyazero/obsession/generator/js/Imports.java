package ua.danyazero.obsession.generator.js;

import java.util.*;

public class Imports {

    private final RuntimeManifest manifest;
    private final Set<String> used = new TreeSet<>();

    public Imports(RuntimeManifest manifest) {
        this.manifest = manifest;
    }

    public String runtime(RuntimeName name) {
        if (!manifest.exports(name.export())) {
            throw new IllegalArgumentException("The generator prints '" + name + "', but the runtime manifest " + manifest.file() + " does not export it");
        }
        used.add(name.export());

        return name.export();
    }

    public void print(JsWriter js) {
        if (used.isEmpty()) return;

        var names = List.copyOf(used);
        js.open("import {");
        for (int i = 0; i < names.size(); i++) {
            var delimiter = i < names.size() - 1 ? "," : "";
            js.line(names.get(i) + delimiter);
        }
        js.close("} from " + JsWriter.string("./" + manifest.file()) + ";");
    }
}
