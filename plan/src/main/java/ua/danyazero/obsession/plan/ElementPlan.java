package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.EventAttribute;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.List;

public record ElementPlan(
        String tag,
        TagKind kind,
        int address,
        List<Attribute> attributes,
        List<EventAttribute> events,
        List<StyleVariable> styles,
        List<PlanNode> children
) implements PlanNode {
    public ElementPlan {
        attributes = List.copyOf(attributes);
        events = List.copyOf(events);
        styles = List.copyOf(styles);
        children = List.copyOf(children);
    }

    public boolean isBound() {
        return address != NONE;
    }
}
