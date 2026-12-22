package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.NonNull;

import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;

class NullChecks {

    private final Javac javac;

    NullChecks(Javac javac) {
        this.javac = javac;
    }

    Expression checked(Expression value, Scope at) {
        return isNeverNull(at) ? value : checked(value);
    }

    Expression unboxed(Expression value, Scope at) {
        return isNeverNull(at) ? value : unboxed(value, javac.typeOf(at));
    }

    Expression assigned(Expression value, Scope at, TypeMirror target) {
        return target.getKind().isPrimitive() ? unboxed(value, at) : value;
    }

    Expression unboxed(Expression value, TypeMirror type) {
        return javac.isBoxed(type) ? checked(value) : value;
    }

    private static Expression checked(Expression value) {
        return value.isError() || value.isNeverNull() ? value : new NonNull(value);
    }

    private boolean isNeverNull(Scope at) {
        return javac.elementOf(at) instanceof VariableElement variable
               && (javac.isQueryItem(variable) || javac.isEventTarget(variable));
    }
}
