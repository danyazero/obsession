package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

public class Constant {

    private Constant() {
    }

    static boolean is(Expression value) {
        return value instanceof LiteralExpression || value instanceof EnumConstantExpression;
    }

    public static String text(Expression value) {
        return switch (value) {
            case LiteralExpression literal -> literal.value() == null ? null : String.valueOf(literal.value());
            case EnumConstantExpression  constant -> constant.constant();
            default -> throw new IllegalArgumentException("A constant is necessary, but the value is " + value);
        };
    }

    public static boolean isTrue(Expression value) {
        return value instanceof LiteralExpression literal && Boolean.TRUE.equals(literal.value());
    }

    static void requireAttributes(String tag, List<Attribute> attributes) {
        for (var attribute : attributes) {
            if (!is(attribute.value())) {
                throw new IllegalArgumentException("<" + tag + "> keeps the dynamic attribute '" + attribute.htmlName() + "' outside its bindings");
            }

            if (
                    attribute.kind() == AttributeKind.BOOLEAN
                    && !(attribute.value() instanceof LiteralExpression literal && literal.value() instanceof Boolean)
            ) {
                throw new IllegalArgumentException("<" + tag + "> has the boolean attribute '" + attribute.htmlName() + "' with the value " + attribute.value());
            }
        }
    }

    static void requireStyles(String tag, List<StyleVariable> styles) {
        for (var style : styles) {
            if (!is(style.value())) {
                throw new IllegalArgumentException("<" + tag + "> keeps the dynamic style '" + style.name() + "' outside its bindings");
            }
        }
    }

}
