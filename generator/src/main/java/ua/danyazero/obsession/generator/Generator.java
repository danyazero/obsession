package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.generator.css.Stylesheet;
import ua.danyazero.obsession.generator.java.JavaActions;
import ua.danyazero.obsession.generator.java.JavaPageShell;
import ua.danyazero.obsession.generator.java.JavaRenderer;
import ua.danyazero.obsession.generator.js.JsBundle;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.generator.names.PageFiles;

import java.nio.charset.StandardCharsets;
import java.util.List;

public final class Generator {

    private Generator() { }

    public static ComponentOutput component(Component input, FieldAccess fieldAccess) {
        var source = JavaRenderer.print(input.hash(), input.blueprint(), input.plan(), fieldAccess);

        return new ComponentOutput(ClassName.renderer(input.blueprint().qualifiedName()), source);
    }

    public static ComponentOutput actions(String component, List<Action> actions) {
        return new ComponentOutput(ClassName.actions(component), JavaActions.print(component, actions));
    }

    public static PageOutput page(Page input) {
        var functions = JsFunctions.of(input.blueprints());
        var bundle = JsBundle.print(input.page(), input.closure(), functions, input.manifest());
        var modules = JsFunctions.modulesOf(functions);
        var bundleFile = filename(input.page().hash(), bundle, "js");

        var stylesheet = Stylesheet.print(input.blueprints());
        var stylesheetFile = stylesheet.isEmpty() ? null : filename(input.page().hash(), stylesheet, "css");

        var className = ClassName.page(input.page().blueprint().qualifiedName());
        var pageFiles = new PageFiles(bundleFile, input.manifest().file(), modules, stylesheetFile);
        var shell = JavaPageShell.print(input.head(), input.page().blueprint(), pageFiles, SharedConstants.of(input.blueprints()));

        return new PageOutput(
                className, shell,
                new Source(bundleFile, bundle),
                modules,
                stylesheetFile == null ? null : new Source(stylesheetFile, stylesheet)
        );
    }

    private static String filename(String name, String content, String extension) {
        return name + "." + Hash.hex(content.getBytes(StandardCharsets.UTF_8)).substring(0, 8) + "." + extension;
    }

}
