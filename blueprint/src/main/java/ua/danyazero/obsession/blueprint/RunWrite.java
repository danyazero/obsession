package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.VariableExpression;

public record RunWrite(String key, VariableExpression target) {

    public RunWrite {
        if (target.kind() != VariableKind.STATE && target.kind() != VariableKind.LOCAL) {
            throw new IllegalArgumentException("A run writes only state or a local variable, but the target of " + key + " is " + target);
        }
    }
}
