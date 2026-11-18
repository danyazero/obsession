package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.List;

public record BoundElement(
        String tag,
        TagKind kind,
        Address address,
        List<Attribute> attributes,
        List<StyleVariable> styles,
        List<Binding> bindings,
        List<PlanNode> children
) implements ElementPlan {

    public BoundElement {
        attributes = List.copyOf(attributes);
        styles = List.copyOf(styles);
        bindings = List.copyOf(bindings);
        children = List.copyOf(children);
        Constant.requireAttributes(tag, attributes);
        Constant.requireStyles(tag, styles);

        if (bindings.isEmpty()) {
            throw new IllegalArgumentException("<" + tag + "> has an address, but nothing to bind");
        }

        if (!children.isEmpty() && bindings.stream().anyMatch(TextContentBinding.class::isInstance)) {
            throw new IllegalArgumentException("<" + tag + "> sets its text by a binding, so it cannot have children");
        }

        if (kind == TagKind.VOID && (!children.isEmpty() || bindings.stream().anyMatch(TextContentBinding.class::isInstance))) {
            throw new IllegalArgumentException("<" + tag + "> is a void element, so it cannot have children");
        }
    }
}