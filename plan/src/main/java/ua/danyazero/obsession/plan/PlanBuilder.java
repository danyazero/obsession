package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

public final class PlanBuilder {

    private PlanBuilder() { }

    public static UnitPlan componentPlan(String qualifiedName, Expression view) {
        return new UnitPlan(qualifiedName, UnitKind.COMPONENT, List.of(node(qualifiedName, view)));
    }

    private static PlanNode node(String owner, Expression expression) {
        return switch (expression) {
            case ElementNode element -> element(owner, element);
            case TextNode text -> new TextPlan(text.value(), PlanNode.NONE);
            case SlotExpression slot -> new SlotPlan(slot.name());
            case ComponentReference reference -> component(owner, reference);
            default -> throw new IllegalArgumentException(owner + " has " + expression.getClass().getSimpleName() + " in its view, and the plan does not support it yet");
        };
    }

    private static ElementPlan element(String owner, ElementNode element) {
        var children = element.children().stream()
                .map(it -> node(owner, it))
                .toList();

        return new ElementPlan(
                element.tag(), element.kind(), PlanNode.NONE,
                element.attributes(), element.events(), element.styles(),
                children
        );
    }
    
    private static ComponentPlan component(String owner, ComponentReference reference) {
        var contents = reference.props().stream()
                .filter(it -> isView(it.value()))
                .map(it -> content(owner, it))
                .toList();

        return new ComponentPlan(reference.qualifiedName(), PlanNode.NONE, contents);
    }

    private static ContentPlan content(String owner, FieldValue prop) {
        var unit = new UnitPlan(owner, UnitKind.SLOT, List.of(node(owner, prop.value())));

        return new ContentPlan(prop.field(), PlanNode.NONE, unit);
    }

    private static boolean isView(Expression value) {
        return value instanceof ElementNode
               || value instanceof TextNode
               || value instanceof ComponentReference;
    }
}
