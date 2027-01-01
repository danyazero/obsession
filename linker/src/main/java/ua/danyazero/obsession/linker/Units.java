package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.ConstructorBinding;
import ua.danyazero.obsession.blueprint.HeadUnit;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.ComponentMethodCall;
import ua.danyazero.obsession.blueprint.expression.ServerRun;
import ua.danyazero.obsession.blueprint.expression.StatusExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public class Units {

    private Units() { }

    public static Expression viewOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().view();
            case HeadUnit head -> head.blueprint().view();
        };
    }

    public static String sourceFileOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().sourceFile();
            case HeadUnit head -> head.blueprint().sourceFile();
        };
    }

    public static List<PropField> propsOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().props();
            case HeadUnit head -> head.blueprint().props();
        };
    }

    public static List<ConstructorBinding> constructorsOf(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().constructors();
            case HeadUnit head -> head.blueprint().constructors();
        };
    }

    public static boolean isBoundary(Unit unit) {
        return hasState(unit)
                || hasLoaders(unit)
                || hasQueries(unit)
                || hasWidgets(unit)
                || hasServerRun(unit)
                || hasStatus(unit)
                || hasMethodCall(unit);
    }

    public static boolean hasState(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> !component.blueprint().state().isEmpty();
            case HeadUnit ignored -> false;
        };
    }

    public static boolean hasLoaders(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> !component.blueprint().loaders().isEmpty();
            case HeadUnit ignored -> false;
        };
    }

    public static boolean hasQueries(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> !component.blueprint().queries().isEmpty();
            case HeadUnit ignored -> false;
        };
    }

    public static boolean hasWidgets(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> !component.blueprint().widgets().isEmpty();
            case HeadUnit ignored -> false;
        };
    }

    public static boolean hasServerRun(Unit unit) {
        return nodesOf(viewOf(unit)).stream()
                .anyMatch(ServerRun.class::isInstance);
    }

    public static boolean hasStatus(Unit unit) {
        return nodesOf(viewOf(unit)).stream()
                .anyMatch(StatusExpression.class::isInstance);
    }

    public static boolean hasMethodCall(Unit unit) {
        return nodesOf(viewOf(unit)).stream()
                .anyMatch(ComponentMethodCall.class::isInstance);
    }

    public static List<VariableExpression> fieldReadsOf(Unit unit) {
        var expressions = new ArrayList<Expression>();
        expressions.add(viewOf(unit));
        if (unit instanceof ComponentUnit component) {
            component.blueprint().queries().forEach(it -> expressions.addAll(it.expressions()));
        }

        var reads = new ArrayList<VariableExpression>();
        for (var expression : expressions) {
            for (var node : nodesOf(expression)) {
                if (node instanceof VariableExpression variable && variable.kind() == VariableKind.FIELD) {
                    reads.add(variable);
                }
            }
        }

        return reads;
    }

    public static List<Expression> nodesOf(Expression expression) {
        var nodes = new ArrayList<Expression>();
        var pending = new ArrayDeque<Expression>();
        pending.push(expression);

        while (!pending.isEmpty()) {
            var node = pending.pop();
            nodes.add(node);
            Children.of(node).reversed().forEach(pending::push);
        }

        return nodes;
    }

    public static Frame frameOf(Unit unit, Position position) {
        return new Frame(unit.qualifiedName(), sourceFileOf(unit), position);
    }
}
