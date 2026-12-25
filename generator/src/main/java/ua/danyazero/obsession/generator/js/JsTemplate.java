package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.generator.markup.*;
import ua.danyazero.obsession.plan.ComponentPlan;
import ua.danyazero.obsession.plan.ElementPlan;
import ua.danyazero.obsession.plan.UnitPlan;

import java.util.Map;

public class JsTemplate {

    private JsTemplate() { }

    public static String print(UnitPlan unit, Map<String, String> hashes, Imports imports) {
        var function = switch (shape(unit)) {
            case ELEMENT -> RuntimeName.TEMPLATE;
            case NODES -> RuntimeName.FRAGMENT;
        };

        return imports.runtime(function) + "(" + JsWriter.string(html(unit, hashes)) + ")";
    }

    public static String html(UnitPlan unit, Map<String, String> hashes) {
        var html = new StringBuilder();
        for (var op : MarkupBuilder.build(unit).ops()) {
            switch (op) {
                case Static(var text) -> html.append(text);
                case Child(var component) -> html.append("<!--$").append(hashOf(component, hashes))
                        .append(" id=").append(component.id().value()).append("--><!--/-->");
                case Slot(var slot) -> html.append("<!--& s=").append(slot.id()).append("--><!--/-->");
                case Each ignored -> { }
                case Push ignored -> { }
                case Pop ignored -> { }
                case Text ignored -> { }
                case Show ignored -> { }
                case Attribute ignored -> { }
                case Style ignored -> { }
                case CallbackCheck ignored -> { }
            }
        }

        return html.toString();
    }

    public static TemplateShape shape(UnitPlan unit) {
        return unit.roots().size() == 1 && unit.roots().getFirst() instanceof ElementPlan
                ? TemplateShape.ELEMENT
                : TemplateShape.NODES;
    }

    private static String hashOf(ComponentPlan child, Map<String, String> hashes) {
        var name = child.qualifiedName();
        var hash = hashes.get(name);
        if (hash == null) {
            throw new IllegalArgumentException("The closure has no component " + name + ", and a template places it");
        }

        return hash;
    }
}
