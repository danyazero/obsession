package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.generator.names.JsNames;
import ua.danyazero.obsession.generator.names.UnitName;
import ua.danyazero.obsession.plan.*;

import java.util.*;

public class JsComponent {

    private static final String REACTIVE_LIST = "ua.danyazero.obsession.api.list.ReactiveList";

    private final Imports imports;
    private final JsExpressions expressions;
    private final Map<String, String> hashes;
    private final SortedSet<String> delegated = new TreeSet<>();

    public JsComponent(Imports imports, Map<String, String> hashes) {
        this.hashes = hashes;
        this.imports = imports;
        this.expressions = new JsExpressions(imports);
    }

    public void descriptor(JsWriter js, ComponentBlueprint component, UnitName name, UnitPlan unit, boolean created) {
        var parts = UnitParts.of(unit);
        var tail = "";
        if (created) {
            js.line("const " + name.template() + " = " + JsTemplate.print(unit, hashes, imports) + ";");
            tail = ", " + name.template();
        }
        if (created && unit.kind() == UnitKind.COMPONENT && !component.state().isEmpty()) {
            var values = new StringJoiner(", ", "(z) => ({ ", ", ...z })");
            for (var field : component.state()) {
                values.add(field.name() + ": " + initial(field));
            }
            tail += ", " + values;
        }

        js.line("const " + name.descriptor() + " = " + imports.runtime(RuntimeName.DESCRIPTOR)
                + "(" + parts.elements().size() + ", " + JsWriter.string(parts.children()) + tail + ");");
    }

    public void function(JsWriter js, ComponentBlueprint component, UnitName name, UnitPlan unit) {
        if (unit.kind() != UnitKind.COMPONENT) {
            throw new IllegalArgumentException("A component function prints the unit of a component, but the unit of " + unit.owner() + " is " + unit.kind());
        }
        if (!unit.owner().equals(component.qualifiedName())) {
            throw new IllegalArgumentException("The plan of " + unit.owner() + " is not the plan of " + component.qualifiedName());
        }

        var parts = UnitParts.of(unit);
        var head = "const " + name.function() + " = (u, p, s) => {";
        if (component.state().isEmpty() && parts.isEmpty()) {
            js.line(head + "};");
            return;
        }

        js.open(head);
        for (var field : component.state()) {
            state(js, field);
        }
        body(js, name, unit, parts);
        js.close("};");
    }

    public List<String> delegatedEvents() {
        return List.copyOf(delegated);
    }

    private void body(JsWriter js, UnitName name, UnitPlan unit, UnitParts parts) {
        if (!parts.children().matches("[csto]*")) {
            throw new IllegalArgumentException("A unit function supports only dynamic texts, components, conditions and slot contents as child boundaries, but " + name + " of " + unit.owner() + " has '" + parts.children() + "'");
        }
        for (var element : parts.elements()) {
            js.line("const " + element(element) + " = u.el[" + element.address().value() + "];");
        }
        for (var element : parts.elements()) {
            events(js, element);
        }
        for (var element : parts.elements()) {
            bindings(js, element);
        }
        for (var boundary : parts.boundaries()) {
            switch (boundary) {
                case BoundaryText text ->
                        js.line("u.text(" + text.id().value() + ", () => " + expressions.value(text.value()) + ");");
                case ComponentPlan child -> component(js, name, child);
                case ShowPlan show -> show(js, name, show);
                default ->
                        throw new IllegalArgumentException("The component function cannot print the boundary " + boundary);
            }
        }
        for (var slot : parts.slots()) {
            js.line("u.slot(" + slot.id() + ", p." + slot.name() + ");");
        }
    }

    private void show(JsWriter js, UnitName name, ShowPlan show) {
        var whenTrue = branch(js, name.whenTrue(show.id()), show.whenTrue());
        var whenFalse = branch(js, name.whenFalse(show.id()), show.whenFalse());

        js.line("u.show(" + show.id().value() + ", () => " + expressions.value(show.condition()) + ", " + whenTrue + ", " + whenFalse + ");");
    }

    private String branch(JsWriter js, UnitName name, UnitPlan branch) {
        if (branch.roots().isEmpty()) return "null, null";

        closure(js, name, branch);
        return name.descriptor() + ", " + name.function();
    }

    private void closure(JsWriter js, UnitName name, UnitPlan unit) {
        var parts = UnitParts.of(unit);
        var head = "const " + name.function() + " = (u) => {";
        if (parts.isEmpty()) {
            js.line(head + "};");
        } else {
            js.open(head);
            body(js, name, unit, parts);
            js.close("};");
        }
    }

    private void component(JsWriter js, UnitName owner, ComponentPlan child) {
        var name = UnitName.of(hashOf(child.qualifiedName()));
        var head = "u.component(" + child.id().value() + ", " + name.descriptor() + ", " + name.function();

        var props = new ArrayList<Map.Entry<String, Expression>>();
        var contents = new ArrayList<String>();
        var seeds = new ArrayList<String>();

        for (var argument : child.arguments()) {
            switch (argument) {
                case ValueArgument value -> {
                    for (var target : value.targets()) {
                        switch (target) {
                            case Target.StateSeed(var field) -> seeds.add(field + ": " + expressions.value(value.value()));
                            case Target.Prop(var field) -> props.add(Map.entry(field, value.value()));
                        }
                    }
                }
                case ViewArgument view -> {
                    for (var content : view.contents()) {
                        contents.add(content.slot() + ": " + content(js, owner, content) + ",");
                    }
                }
            }
        }
        var hasProps = !props.isEmpty() || !contents.isEmpty();

        var tail = seeds.isEmpty() ? ");" : ", { " + String.join(", ", seeds) + " });";
        if (!hasProps) {
            js.line(head + (seeds.isEmpty() ? "" : ", {}") + tail);
            return;
        }

        js.open(head + ", {");
        for (var prop : props) {
             prop(js, prop.getKey(), prop.getValue());
        }
        for (
                var content : contents) {
            js.line(content);
        }
        js.close("}" + tail);
    }

    private String content(JsWriter js, UnitName owner, ContentPlan content) {
        var id = content.id().value();

        return switch (content) {
            case TextContent text -> "u.textContent(" + id + ", () => " + expressions.value(text.value()) + ")";
            case FragmentContent fragment -> {
                var name = owner.slot(content.id());
                closure(js, name, fragment.unit());
                yield "u.content(" + id + ", " + name.descriptor() + ", " + name.function() + ")";
            }
        };
    }

    private void prop(JsWriter js, String name, Expression value) {
        switch (value) {
            case HandlerExpression handler -> expressions.handler(js, name + ": ", handler, ",");
            case VariableExpression variable
                    when variable.kind() == VariableKind.PROP ->
                    js.line(name + ": " + expressions.value(variable) + ",");
            default -> js.line(name + ": () => " + expressions.value(value) + ",");
        }
    }

    private void state(JsWriter js, StateField field) {

        var first = "s." + field.name();
        var signal = isList(field)
                ? "u.listState(" + first + ")"
                : imports.runtime(RuntimeName.SIGNAL) + "(" + first + ")";

        js.line("const " + JsNames.state(field.name()) + " = " + signal + ";");
    }

    private void events(JsWriter js, BoundElement element) {
        for (var event : element.events()) {
            if (!(event.handler() instanceof HandlerExpression handler)) {
                throw new IllegalArgumentException("The event '" + event.htmlName() + "' has no handler expression, but " + event.handler());
            }
            if (event.delegated()) {
                delegated.add(event.jsName());
            }

            var before = imports.runtime(RuntimeName.LISTEN) + "(" + element(element) + ", " + JsWriter.string(event.jsName()) + ", ";
            expressions.handler(js, before, handler, ", " + event.delegated() + ");");
        }
    }

    private void bindings(JsWriter js, BoundElement element) {
        var e = element(element);
        for (var attribute : element.attributes()) {
            if (!Constant.is(attribute.value())) {
                var runtimeName = attribute.kind() == AttributeKind.URL ? RuntimeName.URL_PROPERTY : RuntimeName.PROPERTY;
                binding(js, runtimeName, e + ", " + JsWriter.string(attribute.jsName()) + ", ", attribute.value());
            }
        }

        for (var style : element.styles()) {
            if (!Constant.is(style.value())) {
                binding(js, RuntimeName.STYLE_VALUE, e + ", " + JsWriter.string(style.name()) + ", ", style.value());
            }
        }

        if (element.hasText()) {
            binding(js, RuntimeName.TEXT, e + ", ", element.text());
        }
    }

    private void binding(JsWriter js, RuntimeName helper, String arguments, Expression value) {
        var invocation = imports.runtime(helper) + "(" + arguments + expressions.value(value) + ")";

        js.line(
                value.isReactive()
                        ? imports.runtime(RuntimeName.EFFECT) + "(() => " + invocation + ");"
                        : invocation + ";"
        );

    }

    private String initial(StateField field) {
        if (field.init() != null) {
            return expressions.value(field.init());
        }

        return switch (field.type()) {
            case "boolean" -> "false";
            case "byte", "short", "int", "long", "float", "double" -> "0";
            case "char" -> JsWriter.string("\0");
            default -> "null";
        };
    }

    private String hashOf(String component) {
        var hash = hashes.get(component);
        if (hash == null) {
            throw new IllegalArgumentException("The closure has no component " + component + ", and a unit uses it");
        }

        return hash;
    }

    private String element(BoundElement element) {
        return JsNames.element(element.address());
    }

    private boolean isList(StateField field) {
        var type = field.type();
        var generic = type.indexOf('<');

        return (generic < 0 ? type : type.substring(0, generic)).equals(REACTIVE_LIST);
    }
}
