package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

public final class Blueprints {

    private Blueprints() { }

    public static Position at(int line) {
        return new Position(line, 1);
    }

    public static ComponentReference ref(String name, int line, Argument... arguments) {
        return new ComponentReference(name, List.of(arguments), at(line));
    }

    public static ElementNode div(Expression... children) {
        return new ElementNode("div", TagKind.NORMAL, List.of(), List.of(), List.of(), null, List.of(children), at(1));
    }

    public static ComponentUnit component(String name, Expression... children) {
        return withView(name, div(children));
    }

    public static Argument arg(String prop, Expression value) {
        return new Argument(TypeRef.OBJECT, TypeRef.OBJECT, value, List.of(new Target.Prop(prop)));
    }

    public static LiteralExpression lit(String text) {
        return new LiteralExpression(text, LiteralKind.STRING, at(3));
    }

    public static SlotExpression slot(String name) {
        return new SlotExpression(name, at(3));
    }

    public static VariableExpression prop(String name) {
        return new VariableExpression(name, VariableKind.REACTIVE_PROP, at(4));
    }

    public static VariableExpression field(String name) {
        return new VariableExpression(name, VariableKind.FIELD, at(4));
    }

    public static TextNode text(Expression value) {
        return new TextNode(value, at(2));
    }

    public static ComponentUnit stateful(String name, Expression... children) {
        var simple = name.substring(name.lastIndexOf('.') + 1);

        return new ComponentUnit(new ComponentBlueprint(name, simple, simple + ".java", true, null, null,
                List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), null)), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), div(children)));
    }

    public static ComponentUnit withView(String name, Expression view) {
        var simple = name.substring(name.lastIndexOf('.') + 1);

        return new ComponentUnit(new ComponentBlueprint(name, simple, simple + ".java",
                false, null, null, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), view));
    }

    public static ComponentUnit loading(String name, Expression... children) {
        var simple = name.substring(name.lastIndexOf('.') + 1);

        return new ComponentUnit(new ComponentBlueprint(name, simple, simple + ".java", false, null, null, List.of(),
                List.of(), List.of(), List.of(new Loader("load", List.of("app.TaskService"))), List.of(), List.of(), List.of(), List.of(), List.of(), div(children)));
    }

    public static ComponentUnit querying(String name, Expression... children) {
        return queryingWhen(name, null, children);
    }

    public static ComponentUnit queryingWhen(String name, Expression enabled, Expression... children) {
        var simple = name.substring(name.lastIndexOf('.') + 1);

        return new ComponentUnit(new ComponentBlueprint(name, simple, simple + ".java", false, null, null, List.of(),
                List.of(), List.of(), List.of(), List.of(new QueryField("found", TypeRef.declared("java.lang", "String"), "found$k3f9a", List.of("app.TaskService"), List.of(), 0, enabled)), List.of(), List.of(), List.of(), List.of(), div(children)));
    }

    public static ComponentUnit withWidget(String name, String widget, Expression... children) {
        var simple = name.substring(name.lastIndexOf('.') + 1);

        return new ComponentUnit(new ComponentBlueprint(name, simple, simple + ".java", false, null, null, List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(widget), div(children)));
    }

    public static ElementNode title(String text, int line) {
        return new ElementNode("title", TagKind.NORMAL, List.of(), List.of(), List.of(), null, List.of(text(lit(text))), at(line));
    }

    public static HeadNode headOf(Expression... children) {
        return new HeadNode(List.of(children), at(1));
    }

    public static ComponentUnit page(String name, String title, Expression head) {
        var simple = name.substring(name.lastIndexOf('.') + 1);

        return new ComponentUnit(new ComponentBlueprint(name, simple, simple + ".java", false,
                new PageConfig("/", title, "en", List.of()), head,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), div()));
    }

    public static HeadUnit headComponent(String name, Expression... children) {
        var simple = name.substring(name.lastIndexOf('.') + 1);

        return new HeadUnit(new HeadBlueprint(name, simple, simple + ".java", List.of(), List.of(), headOf(children)));
    }

    public static Source source(Unit... units) {
        var source = new Source();
        for (var unit : units) source.found.put(unit.qualifiedName(), unit);

        return source;
    }

}
