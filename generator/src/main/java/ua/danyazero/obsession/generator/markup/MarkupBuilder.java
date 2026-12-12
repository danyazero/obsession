package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.escape.Urls;
import ua.danyazero.obsession.plan.*;

import java.io.IOException;
import java.io.UncheckedIOException;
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
                case BoundElement element -> element(element, element.address(), element.text(), closing);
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

    private void element(ElementPlan element, Address address, Expression text, String closing) {
        constant.append('<').append(element.tag());
        for (var attribute : element.attributes()) {
            if (Constant.is(attribute.value())) {
                attribute(attribute.htmlName(), attribute.value(), attribute.kind());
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
        escaped(Escape::style, value);
        constant.append(';');
    }

    private void attribute(String name, Expression value, AttributeKind kind) {
        var text = text(value);
        switch (kind) {
            case URL -> attributeValue(name, text == null ? null : Urls.safe(text));
            case VALUE -> attributeValue(name, text);
            case CLASS -> attributeClass(name, text);
            case BOOLEAN -> attributeBoolean(name, value);
        }
    }

    private static String text(Expression value) {
        return switch (value) {
            case LiteralExpression literal -> literal.value() == null ? null : String.valueOf(literal.value());
            case EnumConstantExpression constant -> constant.constant();
            default -> throw new IllegalArgumentException("A constant is necessary, but the value is " + value);
        };
    }

    private void attributeValue(String name, String value) {
        if (value != null) {
            value(name, value);
        }
    }

    private void attributeClass(String name, String value) {
        if (value != null && !value.isEmpty()) {
            value(name, value);
        }
    }

    private void attributeBoolean(String name, Expression value) {
        if (Constant.isTrue(value)) {
            constant.append(' ').append(name);
        }
    }

    private void value(String name, String value) {
        constant.append(' ').append(name).append("=\"");
        escaped(Escape::attribute, value);
        constant.append('"');
    }

    private void staticText(StaticText text) {
        var value = text(text.value());
        if (value != null) escaped(Escape::text, value);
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

    private void escaped(Writer writer, String value) {
        try {
            writer.write(value, constant);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
