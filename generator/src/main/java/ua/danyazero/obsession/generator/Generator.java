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

    public static ComponentOutput component(Component input) {
        var source = JavaRenderer.print(input.hash(), input.blueprint(), input.plan());

        return new ComponentOutput(ClassName.renderer(input.blueprint().qualifiedName()), source);
    }

    public static PageOutput page(Page input) {
        var bundle = JsBundle.print(input.page(), input.closure(), input.manifest());
        var file = filename(input.page().hash(), bundle);

        var className = ClassName.page(input.page().blueprint().qualifiedName());
        var pageFiles = new PageFiles(file, input.manifest().file(), null);
        var shell = JavaPageShell.print(input.head(), input.page().blueprint(), pageFiles);

        return new PageOutput(className, shell, file, bundle);
    }

    private static String filename(String name, String content) {
        return name + "." + Hash.hex(content.getBytes(StandardCharsets.UTF_8)).substring(0, 8) + ".js";
    }

}
