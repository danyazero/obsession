package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.plan.*;

import java.util.ArrayList;
import java.util.List;

public class MarkupBuilder {

    private static final String BOUNDARY_CLOSE = "<!--/-->";

    private final List<Op> ops = new ArrayList<>();
    private final StringBuilder constant = new StringBuilder();

    private MarkupBuilder() { }

    public static Markup build(UnitPlan unit) {
        var builder = new MarkupBuilder();
        builder.nodes(unit.roots(), "");
        builder.flush();

        return new Markup(builder.ops);
    }

    private void nodes(List<PlanNode> nodes, String closing) {
        for (var node : nodes) {
            switch (node) {
                case PlainElement element -> element(element, null, null, closing);
                case BoundElement element -> {
                    callbackChecks(element);
                    element(element, element.address(), element.text(), closing);
                }
                case ComponentPlan child -> add(new Child(child), closing);
                case ShowPlan show -> show(show, closing);
                case ListPlan list -> list(list, closing);
                case StaticText text -> staticText(text);
                case BoundaryText text -> boundaryText(text);
                case SlotPlan slot -> add(new Slot(slot), closing);
                default -> throw new IllegalArgumentException("The markup program does not support " + node.getClass().getSimpleName() + " yet");
            }
        }
    }

    private void list(ListPlan list, String closing) {
        constant.append("<!--$ id=").append(list.id().value()).append("-->");
        add(new Each(list), BOUNDARY_CLOSE + closing);
        constant.append(BOUNDARY_CLOSE);
    }

    private void show(ShowPlan show, String closing) {
        constant.append("<!--$ id=").append(show.id().value()).append("-->");
        var opens = opensBoundary(show.whenTrue().roots()) || opensBoundary(show.whenFalse().roots());
        add(new Show(show), opens ? BOUNDARY_CLOSE + closing : "");
        constant.append(BOUNDARY_CLOSE);
    }

    private void boundaryText(BoundaryText text) {
        constant.append("<!--$ id=").append(text.id().value()).append("-->");
        add(new Text(text.value()));
        constant.append(BOUNDARY_CLOSE);
    }

    private void callbackChecks(BoundElement element) {
        for (var event : element.events()) {
            if (CallbackCheck.isNeeded(event.handler())) add(new CallbackCheck(event.handler()));
        }
    }

    private void element(ElementPlan element, Address address, Expression text, String closing) {
        constant.append('<').append(element.tag());
        for (var attribute : element.attributes()) {
            if (Constant.is(attribute.value())) {
                ConstantMarkup.attribute(attribute.htmlName(), attribute.value(), attribute.kind(), constant);
            }
        }
        if (address != null) {
            constant.append(" o:id=\"").append(address.value()).append('"');
        }
        for (var attribute : element.attributes()) {
            if (!Constant.is(attribute.value())) {
                add(new Attribute(attribute.htmlName(), attribute.value(), attribute.kind()));
            }
        }
        styles(element.styles());
        constant.append('>');

        if (element.kind() == TagKind.VOID) return;

        if (text != null) add(new Text(text));
        var end = "</" + element.tag() + ">";
        nodes(element.children(), end + closing);
        constant.append(end);
    }

    private void styles(List<StyleVariable> styles) {
        if (styles.isEmpty()) return;

        constant.append(" style=\"");
        for (var style : styles) {
            if (Constant.is(style.value())) {
                constantStyle(style.name(), Constant.text(style.value()));
            }
        }
        for (var style : styles) {
            if (!Constant.is(style.value())) {
                add(new Style(style.name(), style.value()));
            }
        }
        constant.append('"');
    }

    private void constantStyle(String name, String value) {
        if (value == null) return;

        constant.append(name).append(':');
        ConstantMarkup.escaped(Escape::style, value, constant);
        constant.append(';');
    }

    private void staticText(StaticText text) {
        ConstantMarkup.text(text.value(), constant);
    }

    private void add(Op op) {
        flush();
        ops.add(op);
    }

    private void add(Op op, String closing) {
        if (closing.isEmpty()) {
            add(op);
            return;
        }

        add(new Push(closing));
        ops.add(op);
        ops.add(Pop.POP);
    }

    private void flush() {
        if (constant.isEmpty()) return;

        ops.add(new Static(constant.toString()));
        constant.setLength(0);
    }

    private static boolean opensBoundary(List<PlanNode> nodes) {
        for (var node : nodes) {
            var opens = switch (node) {
                case ComponentPlan ignored -> true;
                case RowComponent ignored -> true;
                case ListPlan ignored -> true;
                case SlotPlan ignored -> true;
                case ShowPlan show -> opensBoundary(show.whenTrue().roots()) || opensBoundary(show.whenFalse().roots());
                case ElementPlan element -> opensBoundary(element.children());
                case StaticText ignored -> false;
                case BoundaryText ignored -> false;
            };
            if (opens) return true;
        }

        return false;
    }
}
