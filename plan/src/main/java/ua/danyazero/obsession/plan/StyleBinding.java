package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;

public record StyleBinding(StyleVariable style) implements ValueBinding {

    @Override
    public Expression value() {
        return style.value();
    }
}
