package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.Expression;

public record AttributeBinding(Attribute attribute) implements ValueBinding {

    @Override
    public Expression value() {
        return attribute.value();
    }
}
