package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.plan.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

public class MarkupBuilder {

    private final List<Op> ops = new ArrayList<>();
    private final StringBuilder constant = new StringBuilder();

    private MarkupBuilder() { }

    public static Markup build(UnitPlan unit) {
        var builder = new MarkupBuilder();
        builder.nodes(unit.roots());
        builder.flush();

        return new Markup(builder.ops);
    }

    private void nodes(List<PlanNode> nodes) {
        for (var node : nodes) {
            switch (node) {
                case ElementPlan element -> element(element);
                case StaticText text -> staticText(text);
                default -> throw new IllegalArgumentException("The markup program does not support " + node.getClass().getSimpleName() + " yet");
            }
        }
    }
    
    private void element(ElementPlan element) {
        var bindings = element instanceof BoundElement bound
                ? bound.bindings()
                : List.<Binding>of();

        constant.append('<').append(element.tag());
        for (var attribute : element.attributes()) {
            attribute(attribute.htmlName(), attribute.value(), attribute.kind());
        }
        if (element instanceof BoundElement bound) {
            constant.append(" o:id=\"").append(bound.address().value()).append('"');
        }
        for (var binding : bindings) {
            if (binding instanceof AttributeBinding(var attribute)) {
                add(new Attribute(attribute.htmlName(), attribute.value(), attribute.kind()));
            }
        }
        styles(element, bindings);
        constant.append('>');

        if (element.kind() == TagKind.VOID) {
            if (!element.children().isEmpty() || bindings.stream().anyMatch(TextContentBinding.class::isInstance)) {
                throw new IllegalArgumentException("<" + element.tag() + "> is a void element, so it cannot have children");
            }

            return;
        }

        for (var binding : bindings) {
            if (binding instanceof TextContentBinding(var value)) {
                add(new Text(value));
            }
        }

        nodes(element.children());
        constant.append("</").append(element.tag()).append('>');
    }

    private void styles(ElementPlan element, List<Binding> bindings) {
        var dynamic = bindings.stream()
                .filter(StyleBinding.class::isInstance)
                .map(StyleBinding.class::cast)
                .toList();
        if (element.styles().isEmpty() && dynamic.isEmpty()) return;

        constant.append(" style=\"");
        for (var style : element.styles()) {
            var value = text(style.value());
            if (value == null) continue;

            constant.append(style.name()).append(':');
            escaped(Escape::style, value);
            constant.append(';');
        }
        for (var binding : dynamic) {
            add(new Style(binding.style().name(), binding.value()));
        }
        constant.append('"');
    }

    private void attribute(String name, Expression value, AttributeKind kind) {
        var text = text(value);
        switch (kind) {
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
        if (!(value instanceof LiteralExpression literal && literal.value() instanceof Boolean on)) {
            throw new IllegalArgumentException("The boolean attribute '" + name + "' has the value " + value);
        }
        if (on) constant.append(' ').append(name);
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
}
