package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.List;

import ua.danyazero.obsession.analyzer.lowering.style.Declarations.Case;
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

    void merge(Expression condition, Target whenTrue, Target whenFalse) {
        declarations.mergeConditional(condition, whenTrue.declarations(), whenFalse.declarations());
    }

    Target branch() {
        return new Target(declarations().branch(), rule);
    }
    
    Target within(RuleScope nested) {
        return new Target(declarations, nested);
    }

    Case asCase(Expression condition) {
        return new Case(condition, declarations);
    }

    void mergeCases(List<Case> cases, Target otherwise) {
        declarations.mergeCases(cases, otherwise.declarations());
    }
    
	void mark(String group) {
	    declarations.mark(group);
	}

    boolean isPlain() {
        return rule instanceof RuleScope.Plain;
    }

	boolean isUnconditionalRoot() {
	    return declarations.isRoot() && isPlain();
	}
}