package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.generator.Component;
import ua.danyazero.obsession.generator.names.UnitName;
import ua.danyazero.obsession.generator.names.UnitNames;
import ua.danyazero.obsession.plan.CreatedComponents;
import ua.danyazero.obsession.plan.UnitPlan;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class JsBundle {

    private JsBundle() { }

    public static String print(Component root, List<Component> components, RuntimeManifest manifest) {
        var body = new JsWriter();
        var imports = new Imports(manifest);
        var printer = new JsComponent(imports, hashesOf(components), callbacksOf(components));
        var created = CreatedComponents.of(plansOf(components));

        for (var component : components) {
            var createdComponent = created.contains(component.blueprint().qualifiedName());
            for (var unit : UnitNames.of(component.hash(), component.plan())) {
                printer.descriptor(body, component.blueprint(), unit.name(), unit.plan(), createdComponent || unit.name().isCreatedPath());
            }
        }

        for (var component : components) {
            body.newLine();
            printer.function(body, component.blueprint(), UnitName.of(component.hash()), component.plan());
        }

        body.newLine();
        var events = printer.delegatedEvents();
        if (!events.isEmpty()) {
            body.line(imports.runtime(RuntimeName.DELEGATE_EVENTS) + "(" +
                      events.stream()
                              .map(JsWriter::string)
                              .collect(Collectors.joining(", ", "[", "]"))
                      + ");");
        }
        var start = UnitName.of(root.hash());
        body.line(imports.runtime(RuntimeName.START) + "(" + start.descriptor() + ", " + start.function() + ");");

        var header = new JsWriter();
        imports.print(header);
        header.newLine();

        return header.finish() + body.finish();
    }

    private static Map<String, UnitPlan> plansOf(List<Component> components) {
        var plans = new HashMap<String, UnitPlan>();
        for (var component : components) {
            plans.put(component.blueprint().qualifiedName(), component.plan());
        }

        return plans;
    }

    private static Map<String, Set<String>> callbacksOf(List<Component> components) {
        var callbacks = new HashMap<String, Set<String>>();
        for (var component : components) {
            var blueprint = component.blueprint();
            callbacks.put(blueprint.qualifiedName(), blueprint.props().stream()
                    .filter(PropField::isCallback)
                    .map(PropField::name)
                    .collect(Collectors.toUnmodifiableSet()));
        }

        return callbacks;
    }

    private static Map<String, String> hashesOf(List<Component> components) {
        var hashes = new HashMap<String, String>();
        var seen = new HashSet<String>();
        for (var component : components) {
            if (!seen.add(component.hash())) {
                throw new IllegalArgumentException("The closure has the hash " + component.hash() + " more than one time");
            }
            var name = component.blueprint().qualifiedName();
            if (hashes.put(name, component.hash()) != null) {
                throw new IllegalArgumentException("The closure has the component " + name + " more than one time");
            }
        }

        return hashes;
    }

}
