package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.StateField;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.generator.names.JsNames;
import ua.danyazero.obsession.generator.names.UnitName;
import ua.danyazero.obsession.plan.BoundElement;
import ua.danyazero.obsession.plan.Constant;
import ua.danyazero.obsession.plan.UnitKind;
import ua.danyazero.obsession.plan.UnitPlan;

import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

public class JsComponent {

    private static final String REACTIVE_LIST = "ua.danyazero.obsession.api.list.ReactiveList";

    private final Imports imports;
    private final JsExpressions expressions;
    private final SortedSet<String> delegated = new TreeSet<>();

    public JsComponent(Imports imports) {
        this.imports = imports;
        this.expressions = new JsExpressions(imports);
    }

    public void descriptor(JsWriter js, UnitName name, UnitPlan unit) {
        var parts = UnitParts.of(unit);

        js.line("const " + name.descriptor() + " = " + imports.runtime(RuntimeName.DESCRIPTOR)
                + "(" + parts.elements().size() + ", " + JsWriter.string(parts.children()) + ");");
    }

    public void function(JsWriter js, ComponentBlueprint component, UnitName name, UnitPlan unit) {
        if (unit.kind() != UnitKind.COMPONENT) {
            throw new IllegalArgumentException("A component function prints the unit of a component, but the unit of " + unit.owner() + " is " + unit.kind());
        }
        if (!unit.owner().equals(component.qualifiedName())) {
            throw new IllegalArgumentException("The plan of " + unit.owner() + " is not the plan of " + component.qualifiedName());
        }

        var parts = UnitParts.of(unit);
        if (!parts.children().matches("t*")) {
            throw new IllegalArgumentException("The component function supports only dynamic texts as child boundaries, but " + unit.owner() + " has '" + parts.children() + "'");
        }

        var head = "const " + name.function() + " = (u, p, s) => {";
        if (
                component.state().isEmpty()
                && parts.elements().isEmpty()
                && parts.texts().isEmpty()
        ) {
            js.line(head + "};");
            return;
        }

        js.open(head);
        for (var field : component.state()) {
            state(js, field);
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
        for (var text : parts.texts()) {
            js.line("u.text(" + text.id().value() + ", () => " + expressions.value(text.value()) + ");");
        }
        js.close("};");
    }

    public List<String> delegatedEvents() {
        return List.copyOf(delegated);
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
                binding(js, RuntimeName.PROPERTY, e + ", " + JsWriter.string(attribute.jsName()) + ", ", attribute.value());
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


    private String element(BoundElement element) {
        return JsNames.element(element.address());
    }

    private boolean isList(StateField field) {
        var type = field.type();
        var generic = type.indexOf('<');

        return (generic < 0 ? type : type.substring(0, generic)).equals(REACTIVE_LIST);
    }
}
