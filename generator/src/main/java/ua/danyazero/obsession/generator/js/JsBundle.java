package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.generator.names.UnitName;
import ua.danyazero.obsession.generator.names.UnitNames;
import ua.danyazero.obsession.plan.UnitPlan;

import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

public class JsBundle {

    private JsBundle() { }

    public static String print(RuntimeManifest manifest, String root, List<Component> components) {
        var page = components.stream()
                .filter(it -> it.blueprint.qualifiedName().equals(root))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The bundle starts the page " + root + ", but the closure has no plan for it"));

        var imports = new Imports(manifest);
        var printer = new JsComponent(imports);
        var body = new JsWriter();

        var hashes = new HashSet<String>();
        for (var component : components) {
            if (!hashes.add(component.hash)) {
                throw new IllegalArgumentException("The closure has the hash " + component.hash() + " more than one time");
            }
            for (var unit : UnitNames.of(component.hash(), component.plan())) {
                printer.descriptor(body, unit.name(), unit.plan());
            }
        }

        for (var component : components) {
            body.newLine();
            printer.function(body, component.blueprint(), UnitName.of(component.hash()), component.plan());
        }

        body.newLine();
        var events = printer.delegatedEvents();
        if (!events.isEmpty()) {
            body.line(imports.runtime(RuntimeNames.DELEGATE_EVENTS) + "(" +
                      events.stream()
                              .map(JsWriter::string)
                              .collect(Collectors.joining(", ", "[", "]"))
                      + ");");
        }
        var start = UnitName.of(page.hash());
        body.line(imports.runtime(RuntimeNames.START) + "(" + start.descriptor() + ", " + start.function() + ");");

        var header = new JsWriter();
        imports.print(header);
        header.newLine();

        return header.finish() + body.finish();
    }

    public record Component(ComponentBlueprint blueprint, String hash, UnitPlan plan) { }

}
