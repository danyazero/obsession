package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.List;

public record PlainElement(
        String tag,
        TagKind kind,
        List<Attribute> attributes,
        List<StyleVariable> styles,
        List<PlanNode> children
) implements ElementPlan {

    public PlainElement {
        attributes = List.copyOf(attributes);
        children = List.copyOf(children);
        styles = List.copyOf(styles);

        Constant.requireConstants(tag, attributes, styles);
        Constant.requireBoolean(tag, attributes);

        if (kind == TagKind.VOID && !children.isEmpty()) {
            throw new IllegalArgumentException("<" + tag + "> is a void element, so it cannot have children.");
        }
    }
}
