package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.CompoundAssignmentTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.RunArgument;
import ua.danyazero.obsession.blueprint.RunWrite;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.ServerRun;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

class RunLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final Diagnostics diagnostics;

    RunLowering(Javac javac, ValueLowering values, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
    }

    Optional<Expression> lower(Tree statement, Scope scope) {
        if (scope.dependencies().isEmpty()) return Optional.empty();
        if (statement instanceof VariableTree local && local.getInitializer() == null) return Optional.empty();

        var path = scope.advance(statement);
        if (!Uses.any(javac, scope.dependencies(), path)) return Optional.empty();
        if (isBrowserCall(path, scope)) return Optional.empty();

        var copied = statement instanceof VariableTree local && !Uses.any(javac, Set.of(javac.elementOf(path)), path.getParentPath())
                ? scope.at(statement).at(local.getInitializer())
                : scope.at(statement);

        var run = ActionLowering.lower(javac, diagnostics, nameOf(path), copied)
                .map(copy -> run(path, copy, scope))
                .orElse(Expression.ERROR);

        return Optional.of(run);
    }

    Expression value(Tree expression, Scope scope) {
        var expressionScope = scope.at(expression);

        return ActionLowering.value(javac, diagnostics, nameOf(expressionScope.path()), expressionScope)
                .map(copy -> run(expressionScope.path(), copy, scope))
                .orElse(Expression.ERROR);
    }

    Optional<List<RunArgument>> arguments(CopiedAction copy, Scope scope) {
        var arguments = new ArrayList<RunArgument>();
        for (var argument : copy.action().arguments()) {
            var read = copy.reads().get(argument.key());
            var value = values.lower(read.getLeaf(), scope.at(read.getParentPath()));
            if (value.isError()) return Optional.empty();

            var browserOnly = browserOnly(value);
            if (browserOnly.isPresent()) {
                diagnostics.error(read, browserOnly.get(), argument.key());
                return Optional.empty();
            }

            arguments.add(new RunArgument(argument.key(), value));
        }

        return Optional.of(arguments);
    }

    private Expression run(TreePath statement, CopiedAction copy, Scope scope) {
        var action = copy.action();
        scope.owner().addAction(action);

        var arguments = arguments(copy, scope);
        if (arguments.isEmpty()) return Expression.ERROR;

        var writes = new ArrayList<RunWrite>();
        if (action.result() instanceof ActionResult.Written(var key)) {
            var target = target(statement, scope);
            if (target.isError()) return Expression.ERROR;

            writes.add(new RunWrite(key, (VariableExpression) target));
        }

        return new ServerRun(
                scope.owner().getQualifiedName(),
                action.name(),
                (int) javac.offsetOf(statement),
                0,
                arguments.get(),
                writes,
                action.result() == ActionResult.VALUE,
                javac.positionOf(statement)
        );
    }

    private Expression target(TreePath statement, Scope scope) {
        if (statement.getLeaf() instanceof VariableTree declaration) return values.lower(declaration, scope);

        var expression = statement.getLeaf() instanceof ExpressionStatementTree tree
                ? new TreePath(statement, tree.getExpression())
                : statement;
        var variable = switch (expression.getLeaf()) {
            case AssignmentTree assignment -> assignment.getVariable();
            case CompoundAssignmentTree assignment -> assignment.getVariable();
            default -> throw new IllegalStateException("A run writes a value only from an assignment, but the statement is " + expression.getLeaf().getKind());
        };
        var at = scope.at(expression);
        var target = values.lower(variable, at);
        if (target.isError()) return Expression.ERROR;

        return switch (target) {
            case VariableExpression read when read.kind() == VariableKind.STATE
                                              || read.kind() == VariableKind.BOUND
                                              || read.kind() == VariableKind.LOCAL -> read;
            case VariableExpression read when read.kind() == VariableKind.PROP || read.kind() == VariableKind.REACTIVE_PROP ->
                    diagnostics.error(at.advance(variable), ErrorCode.VALUE_PROP_ASSIGNED, read.name());
            default -> diagnostics.error(at.advance(variable), ErrorCode.STMT_RUN_WRITE_TARGET, variable);
        };
    }

    private String nameOf(TreePath statement) {
        var handler = statement;
        while (!(handler.getLeaf() instanceof MethodTree || handler.getLeaf() instanceof LambdaExpressionTree)) {
            handler = handler.getParentPath();
        }

        return handler.getLeaf() instanceof MethodTree method ? method.getName().toString() : "lambda";
    }

    private static Optional<ErrorCode> browserOnly(Expression value) {
        if (!(value instanceof VariableExpression variable)) return Optional.empty();

        return switch (variable.kind()) {
            case EVENT -> Optional.of(ErrorCode.STMT_RUN_EVENT);
            case PROP -> Optional.of(ErrorCode.STMT_RUN_CALLBACK);
            case FIELD -> Optional.of(ErrorCode.STMT_RUN_FIELD);
            default -> Optional.empty();
        };
    }

    private boolean isBrowserCall(TreePath statement, Scope scope) {
        var value = switch (statement.getLeaf()) {
            case ExpressionStatementTree tree -> new TreePath(statement, tree.getExpression());
            case VariableTree tree -> new TreePath(statement, tree.getInitializer());
            default -> statement;
        };
        value = switch (value.getLeaf()) {
            case AssignmentTree assignment -> new TreePath(value, assignment.getExpression());
            case CompoundAssignmentTree assignment -> new TreePath(value, assignment.getExpression());
            default -> value;
        };

        return value.getLeaf() instanceof MethodInvocationTree invocation && values.isBrowserCall(invocation, scope.at(value));
    }
}
