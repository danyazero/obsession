package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.generator.java.JavaPageShell;
import ua.danyazero.obsession.generator.java.JavaRenderer;
import ua.danyazero.obsession.generator.js.JsBundle;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.generator.names.PageFiles;

import java.nio.charset.StandardCharsets;

public final class Generator {

    private Generator() { }

    public static ComponentOutput component(ComponentInput input) {
        var source = JavaRenderer.print(input.hash(), input.blueprint(), input.plan());

        return new ComponentOutput(ClassName.renderer(input.blueprint().qualifiedName()), source);
    }

    public static PageOutput page(PageInput input) {
        var bundle = JsBundle.print(input.page(), input.closure(), input.manifest());
        var file = input.page().hash() + "." + Hash.hex(bundle.getBytes(StandardCharsets.UTF_8)).substring(0, 8) + ".js";
        var shell = JavaPageShell.print(input.page().blueprint(), new PageFiles(file, input.manifest().file(), null));

        return new PageOutput(ClassName.page(input.page().blueprint().qualifiedName()), shell, file, bundle);
    }

}
