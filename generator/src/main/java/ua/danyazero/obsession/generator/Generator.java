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
        var source = JavaRenderer.print(input.blueprint(), input.hash(), input.plan());

        return new ComponentOutput(ClassName.renderer(input.blueprint().qualifiedName()), source);
    }

    public static PageOutput page(PageInput input) {
        var page = input.closure().stream()
                .filter(it -> it.blueprint().qualifiedName().equals(input.page()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The closure of the page " + input.page() + " has no plan for it"));

        var bundle = JsBundle.print(input.runtime(), input.page(), input.closure());
        var file = page.hash() + "." + Hash.hex(bundle.getBytes(StandardCharsets.UTF_8)).substring(0, 8) + ".js";
        var shell = JavaPageShell.print(page.blueprint(), new PageFiles(file, input.runtime().file(), null));

        return new PageOutput(ClassName.page(input.page()), shell, file, bundle);
    }

}
