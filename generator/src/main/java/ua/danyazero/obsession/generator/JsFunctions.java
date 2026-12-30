package ua.danyazero.obsession.generator;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.JsExport;

import java.util.Comparator;
import java.util.List;

public final class JsFunctions {

    private JsFunctions() { }

    public static List<JsExport> of(List<ComponentBlueprint> components) {
        return components.stream()
                .flatMap(it -> it.functions().stream())
                .distinct()
                .sorted(Comparator.comparing(JsExport::module).thenComparing(JsExport::name))
                .toList();
    }

    public static List<String> modulesOf(List<JsExport> functions) {
        return functions.stream().map(JsExport::module).distinct().toList();
    }
}
