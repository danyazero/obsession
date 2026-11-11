package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.EventAttribute;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.List;

public sealed interface ElementPlan extends PlanNode permits PlainElement, BoundElement {

    String tag();

    TagKind kind();

    List<Attribute> attributes();

    List<StyleVariable> styles();

    List<PlanNode> children();

}
