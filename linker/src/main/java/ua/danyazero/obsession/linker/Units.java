package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.ArrayDeque;

public class Units {

    private Units() { }

    public static Expression viewOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().view();
        };
    }

    public static String sourceFileOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().sourceFile();
        };
    }

    public static boolean isInlinable(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().state().isEmpty()
                                            && !readsField(component.blueprint().view());
        };
    }

    private static boolean readsField(Expression expression) {
        var pending = new ArrayDeque<Expression>();
        pending.push(expression);

        while (!pending.isEmpty()) {
            var node = pending.pop();
            if (node instanceof VariableExpression variable && variable.kind() == VariableKind.FIELD) return true;

            Children.of(node).forEach(pending::push);
        }

        return false;
    }

    public static Frame frameOf(Unit unit, Position position) {
        return new Frame(unit.qualifiedName(), sourceFileOf(unit), position);
    }
}
