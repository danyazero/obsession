package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.EventAttribute;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.WidgetMount;

import java.util.List;

public record ElementAttributes(
        List<Attribute> attributes,
        List<EventAttribute> events,
        List<StyleVariable> styles,
        WidgetMount mount
) {
    public static final ElementAttributes EMPTY = new ElementAttributes(List.of(), List.of(), List.of(), null);

    public ElementAttributes {
        attributes = List.copyOf(attributes);
        events = List.copyOf(events);
        styles = List.copyOf(styles);
    }

    public void apply(ElementNode.Builder element) {
        attributes.forEach(element::addAttribute);
        events.forEach(element::addEvent);
        styles.forEach(element::addStyle);
        element.mount(mount);
    }
}
