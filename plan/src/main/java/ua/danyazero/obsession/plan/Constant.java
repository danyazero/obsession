package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

public class Constant {

    private Constant() { }

    static boolean is(Expression value) {
        return value instanceof LiteralExpression || value instanceof EnumConstantExpression;
    }

    static void requireAttributes(String tag, List<Attribute> attributes) {
        for (var attribute : attributes) {
            if (!is(attribute.value())) {
                throw new IllegalArgumentException("<" + tag + "> keeps the dynamic attribute '" + attribute.htmlName() + "' outside its bindings");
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
