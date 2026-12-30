package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.generator.JsFunctions;

import java.util.*;
import java.util.stream.Collectors;

public class Imports {

    private final RuntimeManifest manifest;
    private final List<JsExport> functions;
    private final Set<String> used = new TreeSet<>();

    public Imports(RuntimeManifest manifest, List<JsExport> functions) {
        this.manifest = manifest;
        this.functions = List.copyOf(functions);
    }

    public String runtime(RuntimeName name) {
        if (!manifest.exports(name.export())) {
            throw new IllegalArgumentException("The generator prints '" + name + "', but the runtime manifest " + manifest.file() + " does not export it");
        }
        used.add(name.export());

        return name.export();
    }

    public String function(JsExport function) {
        var index = functions.indexOf(function);
        if (index < 0) {
            throw new IllegalArgumentException("The generator prints a call of " + function + ", but no component of the page has it in its functions");
        }

        return "_x" + index;
    }

    public void print(JsWriter js) {
        printRuntime(js);
        for (var module : JsFunctions.modulesOf(functions)) {
            var names = functions.stream()
                    .filter(it -> it.module().equals(module))
                    .map(it -> it.name() + " as " + function(it))
                    .collect(Collectors.joining(", ", "{ ", " }"));
            js.line("import " + names + " from " + JsWriter.string("./js/" + module) + ";");
        }
    }

    private void printRuntime(JsWriter js) {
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
