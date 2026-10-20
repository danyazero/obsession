package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.List;

import ua.danyazero.obsession.analyzer.lowering.style.Declarations.Key;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.expression.Expression;

record Target(
    Declarations declarations,
    RuleScope rule
) {
    void set(String property, Expression value, List<String> longhands) {
        declarations.set(new Key(rule, property), value, longhands);
    }

    Target within(RuleScope nested) {
        return new Target(declarations, nested);
    }

    boolean isPlain() {
        return rule instanceof RuleScope.Plain;
    }
}