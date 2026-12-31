package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

public class Views {

    static final Position AT = new Position(1, 1);

    private Views() { }

    static LiteralExpression lit(String text) {
        return new LiteralExpression(text, LiteralKind.STRING, AT);
    }

    static VariableExpression state(String name) {
        return new VariableExpression(name, VariableKind.STATE, AT);
    }

    static VariableExpression prop(String name) {
        return new VariableExpression(name, VariableKind.PROP, AT);
    }

    static TextNode text(Expression value) {
        return new TextNode(value, AT);
    }

    static TextNode dynamic() {
        return text(state("count"));
    }

    static Attribute attribute(String name, Expression value) {
        return new Attribute(name, name, value, AttributeKind.VALUE, AT);
    }

    static EventAttribute click() {
        return new EventAttribute("onclick", "click", true, new HandlerExpression(null, List.of(), lit("x"), AT), AT);
    }

    static EventAttribute focus() {
        return new EventAttribute("onfocus", "focus", false, new HandlerExpression(null, List.of(), lit("x"), AT), AT);
    }

    static ElementNode element(String tag, List<Attribute> attributes, List<EventAttribute> events,
                               List<StyleVariable> styles, Expression... children) {
        return new ElementNode(tag, TagKind.NORMAL, attributes, events, styles, null, List.of(children), AT);
    }

    static ElementNode div(Expression... children) {
        return element("div", List.of(), List.of(), List.of(), children);
    }

    static WidgetMount mount(Expression... arguments) {
        return new WidgetMount(new JsExport("acme/charts.js", "chart"), List.of(arguments), null, AT);
    }

    static ElementNode mounted(WidgetMount mount, Expression... children) {
        return new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), mount, List.of(children), AT);
    }

    static ElementNode clickable(String tag, Expression... children) {
        return element(tag, List.of(), List.of(click()), List.of(), children);
    }

    static ComponentReference reference(String name, Argument... arguments) {
        return new ComponentReference(name, List.of(arguments), AT);
    }

    static List<ContentPlan> contents(List<ArgumentPlan> arguments) {
        return arguments.stream()
                .flatMap(it -> it instanceof ViewArgument view ? view.contents().stream() : Stream.empty())
                .toList();
    }

    static Argument content(String prop, Expression value) {
        return new Argument(TypeRef.OBJECT, TypeRef.OBJECT, value, List.of(new Target.Prop(prop)));
    }

    static LiteralExpression nothing() {
        return new LiteralExpression(null, LiteralKind.NULL, AT);
    }

    static ConditionExpression when(Expression whenTrue, Expression whenFalse) {
        return new ConditionExpression(state("open"), whenTrue, whenFalse, AT);
    }

    static RefRead read(Expression ref, RefFacet facet) {
        return new RefRead(ref, facet, AT);
    }

    static ShowPlan show(ElementPlan parent, int index) {
        return assertInstanceOf(ShowPlan.class, parent.children().get(index));
    }

    static VariableExpression item(String name) {
        return new VariableExpression(name, VariableKind.LOOP_ITEM, AT);
    }

    static EachNode each(Expression row) {
        return new EachNode(state("tasks"), item("task"), TypeRef.declared("app", "Task"), row, new ListKey.Field("id"), AT);
    }

    static EachNode eachOf(Expression source, Expression row) {
        return new EachNode(source, item("task"), TypeRef.declared("app", "Task"), row, new ListKey.Field("id"), AT);
    }

    static ListQuery query(Expression root, ListStage... stages) {
        return new ListQuery(root, List.of(stages), AT);
    }

    static ListStage.Where where(Expression predicate) {
        return new ListStage.Where(new VariableExpression("t", VariableKind.LOCAL, AT), predicate);
    }

    static ListPlan list(ElementPlan parent, int index) {
        return assertInstanceOf(ListPlan.class, parent.children().get(index));
    }

    static UnitPlan plan(Expression view) {
        return PlanBuilder.componentPlan("app.Home", view);
    }

    static ElementPlan root(UnitPlan unit) {
        return assertInstanceOf(ElementPlan.class, unit.roots().getFirst());
    }

    static ElementPlan child(ElementPlan parent, int index) {
        return assertInstanceOf(ElementPlan.class, parent.children().get(index));
    }

    static BoundElement bound(PlanNode node) {
        return assertInstanceOf(BoundElement.class, node);
    }

    static ComponentPlan component(ElementPlan parent, int index) {
        return assertInstanceOf(ComponentPlan.class, parent.children().get(index));
    }

    static UnitPlan unitOf(ContentPlan content) {
        return assertInstanceOf(FragmentContent.class, content).unit();
    }
}
