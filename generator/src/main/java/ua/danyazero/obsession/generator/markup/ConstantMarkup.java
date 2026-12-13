package ua.danyazero.obsession.generator.markup;

import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.escape.Escape;
import ua.danyazero.obsession.escape.Urls;
import ua.danyazero.obsession.plan.Constant;

import java.io.IOException;
import java.io.UncheckedIOException;

public final class ConstantMarkup {

    private ConstantMarkup() { }

    public static void attribute(String name, Expression value, AttributeKind kind, StringBuilder out) {
        var text = Constant.text(value);
        switch (kind) {
            case URL -> value(name, text == null ? null : Urls.safe(text), out);
            case VALUE -> value(name, text, out);
            case CLASS -> {
                if (text != null && !text.isEmpty()) value(name, text, out);
            }
            case BOOLEAN -> {
                if (Constant.isTrue(value)) out.append(' ').append(name);
            }
        }
    }

    public static void text(Expression value, StringBuilder out) {
        var text = Constant.text(value);
        if (text != null) escaped(Escape::text, text, out);
    }

    public static void escaped(Writer writer, String value, StringBuilder out) {
        try {
            writer.write(value, out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void value(String name, String value, StringBuilder out) {
        if (value == null) return;

        out.append(' ').append(name).append("=\"");
        escaped(Escape::attribute, value, out);
        out.append('"');
    }
}
