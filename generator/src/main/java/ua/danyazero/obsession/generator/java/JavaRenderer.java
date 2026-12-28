package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.CallbackReference;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.generator.FieldAccess;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.MemberExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.generator.markup.*;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.plan.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class JavaRenderer {

    private static final String RUNTIME = "ua.danyazero.obsession.runtime.";

    private final String hash;
    private final JavaWriter java;
    private final JavaExpressions expressions;
    private final Map<String, String> constants = new HashMap<>();
    private int contents;
    private int lists;

    private JavaRenderer(String hash, ClassName name, FieldAccess fieldAccess) {
        this.hash = hash;
        this.java = new JavaWriter(name);
        this.expressions = new JavaExpressions(java, fieldAccess);
    }

    public static String print(String hash, ComponentBlueprint component, UnitPlan plan, FieldAccess fieldAccess) {
        if (plan.kind() != UnitKind.COMPONENT) {
            throw new IllegalArgumentException("A renderer prints the unit of a component, but the unit of " + plan.owner() + " is " + plan.kind());
        }
        if (!plan.owner().equals(component.qualifiedName())) {
            throw new IllegalArgumentException("The plan of " + plan.owner() + " is not the plan of " + component.qualifiedName());
        }

        var renderer = new JavaRenderer(hash, ClassName.renderer(component.qualifiedName()), fieldAccess);
        renderer.render(component, plan);

        return renderer.java.finish();
    }

    static void prepare(JavaWriter java, JavaExpressions expressions, ComponentBlueprint component) {
        loaders(java, component);
        queries(java, expressions, component);
    }

    private static void loaders(JavaWriter java, ComponentBlueprint component) {
        for (var loader : component.loaders()) {
            var dependencies = loader.dependencies().stream()
                    .map(it -> dependency(java, it))
                    .collect(Collectors.joining(", "));
            java.line("self." + loader.name() + "(" + dependencies + ");");
        }
    }

    private static void queries(JavaWriter java, JavaExpressions expressions, ComponentBlueprint component) {
        for (var query : component.queries()) {
            var values = Stream.concat(
                    query.dependencies().stream().map(it -> dependency(java, it)),
                    query.arguments().stream().map(it -> expressions.print(it.value()))
            ).collect(Collectors.joining(", "));
            var call = java.type(ClassName.actions(component.qualifiedName()).qualifiedName()) + "." + query.action() + "(" + values + ")";
            var enabled = query.enabled() == null ? "" : "() -> " + expressions.print(query.enabled()) + ", ";

            java.line("ctx.query(" + JavaWriter.string(component.qualifiedName() + "." + query.name()) + ", "
                      + expressions.field(query.name()) + ", " + enabled + "() -> " + call + ");");
        }
    }

    private static String dependency(JavaWriter java, String type) {
        return "ctx.dependency(" + java.type(type) + ".class)";
    }

    private void render(ComponentBlueprint component, UnitPlan plan) {
        java.open("public static void render("
                  + java.type(component.qualifiedName()) + " self, "
                  + java.type(RUNTIME + "RenderContext") + " ctx, "
                  + java.type(RUNTIME + "Boundary") + " at) throws "
                  + java.type("java.lang.Exception") + " {"
        );

        if (!component.isPage()) {
            prepare(java, expressions, component);
        }
        open(component);
        ops(plan);
        java.line("ctx.close();");
        java.close("}");
    }

    private void ops(UnitPlan unit) {
        for (var local : unit.locals()) {
            java.line(java.type(local.type()) + " " + JavaExpressions.name(local.name()) + " = " + expressions.print(local.value()) + ";");
        }
        for (var op : MarkupBuilder.build(unit).ops()) {
            op(op);
        }
    }

    private void open(ComponentBlueprint component) {
        var head = "ctx.open(at, " + JavaWriter.string(hash) + ", s -> ";
        var props = props(component);

        if (component.state().isEmpty() && props.isEmpty() && component.queries().isEmpty()) {
            java.line(head + "{ });");
            return;
        }

        java.open(head + "{");
        for (var field : component.state()) {
            java.line("s.state(" + JavaWriter.string(field.name()) + ", self." + field.name() + ");");
        }
        for (var prop : props) {
            java.line("s.prop(" + JavaWriter.string(prop.name()) + ", " + expressions.field(prop.name()) + ");");
        }
        for (var query : component.queries()) {
            java.line("s.query(" + JavaWriter.string(query.name()) + ", " + expressions.field(query.name()) + ");");
        }
        java.close("});");
    }

    private void op(Op op) {
        switch (op) {
            case Push(var closing) -> java.line("ctx.push(" + constant(closing) + ");");
            case Pop ignored -> java.line("ctx.pop();");
            case CallbackCheck(var handler) -> callbackCheck(handler);
            case Child child -> child(child.component());
            case Show(var show) -> show(show);
            case Each(var list) -> list(list);
            case Slot(var slot) ->
                    java.line("((" + java.type(RUNTIME + "Content") + ") " + expressions.field(slot.name()) + ").write();");
            case Static constant -> java.line("ctx.write(" + constant(constant.text()) + ");");
            case Text text -> java.line("ctx.text(" + expressions.print(text.value()) + ");");
            case Attribute attribute ->
                    java.line("ctx." + method(attribute.kind()) + "(" + JavaWriter.string(attribute.name()) + ", " + expressions.print(attribute.value()) + ");");
            case Style style ->
                    java.line("ctx.style(" + JavaWriter.string(style.name()) + ", " + expressions.print(style.value()) + ");");
        }
    }

    private void list(ListPlan list) {
        var number = lists++;
        var keys = "keys$" + number;
        var item = new VariableExpression(list.itemName(), VariableKind.LOOP_ITEM, Position.NONE);
        Expression key = switch (list.key()) {
            case ListKey.Field(var name) -> new MemberExpression(name, item, Position.NONE);
            case ListKey.Item ignored -> item;
        };
        var source = expressions.print(list.source());

        var component = list.row().roots().getFirst() instanceof RowComponent row ? row : null;
        java.line("var " + keys + " = ctx.keys();");
        var index = "index$" + number;
        var items = "items$" + number;
        if (list.tracksPosition() || component != null) {
            java.line("var " + items + " = " + source + ";");
            java.line("var " + index + " = 0;");
            expressions.count(item, index, items);
            source = items;
        }
        java.open("for (" + java.type(list.itemType()) + " " + expressions.print(item) + " : " + source + ") {");
        var boundary = java.type(RUNTIME + "Boundary") + ".key(" + keys + ".next(" + expressions.print(key) + "))";
        if (component != null) {
            if (!list.row().locals().isEmpty()) {
                throw new IllegalArgumentException("A row that is a component cannot declare local variables, but the row of " + list.row().owner() + " declares " + list.row().locals());
            }
            var ref = "ctx.ref(" + expressions.print(item) + ", " + index + ", " + items + ".size())";
            rowComponent(component, item, ref, boundary);
        } else {
            java.line("ctx.open(" + boundary + ");");
            ops(list.row());
            java.line("ctx.close();");
        }

        if (list.tracksPosition() || component != null) {
            java.line(index + "++;");
            expressions.stopCounting(item);
        }
        java.close("}");
    }

    private void callbackCheck(Expression handler) {
        switch (handler) {
            case CallbackReference reference -> java.line(expressions.checked(reference) + ";");
            case ConditionExpression choice -> {
                var condition = expressions.print(choice.condition());
                callbackCheck(condition, choice.left());
                callbackCheck("!(" + condition + ")", choice.right());
            }
            default -> { }
        }
    }

    private void callbackCheck(String condition, Expression handler) {
        if (!CallbackCheck.isNeeded(handler)) return;

        java.open("if (" + condition + ") {");
        callbackCheck(handler);
        java.close("}");
    }

    private void show(ShowPlan show) {
        java.open("if (" + expressions.print(show.condition()) + ") {");
        ops(show.whenTrue());
        if (!show.whenFalse().roots().isEmpty()) {
            java.reopen("} else {");
            ops(show.whenFalse());
        }
        java.close("}");
    }

    private void child(ComponentPlan child) {
        var renderer = java.type(ClassName.renderer(child.qualifiedName()).qualifiedName());
        var arguments = child.arguments().stream()
                .map(this::argument)
                .collect(Collectors.joining(", "));

        java.line(renderer + ".render(new " + java.type(child.qualifiedName()) + "(" + arguments + "), ctx, " + java.type(RUNTIME + "Boundary") + ".id(" + child.id().value() + "));");
    }

    private void rowComponent(RowComponent row, VariableExpression item, String ref, String boundary) {
        var renderer = java.type(ClassName.renderer(row.qualifiedName()).qualifiedName());
        var arguments = row.arguments().stream()
                .map(it -> isItem(it, item) ? ref : argument(it))
                .collect(Collectors.joining(", "));

        java.line(renderer + ".render(new " + java.type(row.qualifiedName()) + "(" + arguments + "), ctx, " + boundary + ");");

    }

    private String argument(ArgumentPlan argument) {
        return switch (argument) {
            case ValueArgument value -> expressions.print(value.value());
            case ViewArgument view -> "(" + java.type(view.type()) + ") " + viewOf(view);
        };
    }

    private String viewOf(ViewArgument view) {

        var contents = view.contents();
        if (contents.isEmpty()) return "null";
        if (contents.size() > 1) {
            throw new IllegalArgumentException("A view argument gives its content to one slot, but it gives it to " + contents.size());
        }

        return contentOf(contents.getFirst());
    }

    private String contentOf(ContentPlan content) {
        var name = "content" + contents++;

        java.open(java.type(RUNTIME + "Content") + " " + name + " = () -> {");
        java.line("ctx.openContent(" + JavaWriter.string(hash) + ", " + content.id().value() + ");");

        switch (content) {
            case TextContent text -> java.line("ctx.text(" + expressions.print(text.value()) + ");");
            case FragmentContent fragment -> ops(fragment.unit());
        }
        java.line("ctx.close();");
        java.close("};");

        return name;
    }

    static String method(AttributeKind kind) {
        return switch (kind) {
            case URL -> "urlAttribute";
            case VALUE -> "attribute";
            case CLASS -> "classAttribute";
            case BOOLEAN -> "booleanAttribute";
        };
    }

    private String constant(String text) {
        return constants.computeIfAbsent(text, it ->
                java.constant("byte[]", java.type(RUNTIME + "Html") + ".bytes(" + JavaWriter.string(it) + ")"));
    }

    private static List<PropField> props(ComponentBlueprint component) {
        if (!component.isPage()) return List.of();

        return component.props().stream()
                .filter(it -> !it.isCallback())
                .toList();
    }

    private boolean isItem(ArgumentPlan argument, VariableExpression item) {
        return argument instanceof ValueArgument value
               && value.value() instanceof VariableExpression variable
               && variable.kind() == VariableKind.LOOP_ITEM
               && variable.name().equals(item.name());
    }
}
