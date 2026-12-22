package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.NonNull;

import javax.lang.model.element.VariableElement;

class NullChecks {

    private final Javac javac;

    NullChecks(Javac javac) {
        this.javac = javac;
    }

    Expression checked(Expression value, Scope at) {
        if (value.isError() || value.isNeverNull() || isNeverNull(at)) return value;

        return new NonNull(value);
    }

    private boolean isNeverNull(Scope at) {
        return javac.elementOf(at) instanceof VariableElement variable
               && (javac.isQueryItem(variable) || javac.isEventTarget(variable));
    }
}
