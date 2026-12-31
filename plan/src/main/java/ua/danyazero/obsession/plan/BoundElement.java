package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

public record BoundElement(
        String tag,
        TagKind kind,
        Address address,
        List<Attribute> attributes,
        List<EventAttribute> events,
        List<StyleVariable> styles,
        WidgetMount mount,
        List<PlanNode> children,
        Expression text
) implements ElementPlan {

    public BoundElement {
        attributes = List.copyOf(attributes);
        styles = List.copyOf(styles);
        events = List.copyOf(events);
        children = List.copyOf(children);

        Constant.requireBoolean(tag, attributes);

        if (
                Constant.all(attributes, styles)
                && events.isEmpty()
                && mount == null
                && text == null
        ) {
            throw new IllegalArgumentException("<" + tag + "> has an address, but nothing to bind");
        }

        if (text != null && !children.isEmpty()) {
            throw new IllegalArgumentException("<" + tag + "> sets its text by a binding, so it cannot have children");
        }

        if (kind == TagKind.VOID && (!children.isEmpty() || text != null)) {
            throw new IllegalArgumentException("<" + tag + "> is a void element, so it cannot have children");
        }
    }

    public boolean hasText() {
        return text != null;
    }

}