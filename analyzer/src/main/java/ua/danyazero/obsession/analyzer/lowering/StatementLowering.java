package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import java.util.ArrayList;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.IfStatement;
import ua.danyazero.obsession.blueprint.expression.LocalDeclaration;
import ua.danyazero.obsession.blueprint.expression.ReturnStatement;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

public class StatementLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final Diagnostics diagnostics;

    public StatementLowering(
        Javac javac,
        ValueLowering values,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
    }

    public Expression lower(Tree tree, Scope scope) {
        if (tree instanceof BlockTree block) return block(block, scope);

        return values.lower(tree, scope);
    }

    private Expression lowerStatement(StatementTree statement, Scope scope) {
        return switch (statement) {
            case ExpressionStatementTree expression -> values.lower(expression.getExpression(), scope.at(expression));
            case VariableTree local -> local(local, scope);
            case IfTree condition -> condition(condition, scope);
            case ReturnTree ignored -> new ReturnStatement(javac.positionOf(scope.advance(statement)));
            default -> diagnostics.error(scope.advance(statement), ErrorCode.STMT_UNSUPPORTED, statement.getKind());
        };
    }

    private Expression local(VariableTree tree, Scope scope) {
        var at = scope.at(tree);
        var initializer = tree.getInitializer();
        var value = initializer == null ? null : values.lower(initializer, at);
        if (value != null && value.isError()) return Expression.ERROR;
        if (!(values.lower(tree, scope) instanceof VariableExpression variable)) return Expression.ERROR;

        return new LocalDeclaration(variable, javac.printedName(javac.typeOf(at)), value, javac.positionOf(at.path()));
    }

    private Expression condition(IfTree tree, Scope scope) {
        var at = scope.at(tree);
        var conditionTree = tree.getCondition() instanceof ParenthesizedTree parenthesized
                ? parenthesized.getExpression()
                : tree.getCondition();
        var condition = values.lower(conditionTree, at);
        var then = branch(tree.getThenStatement(), at);
        var otherwise = tree.getElseStatement() == null ? null : branch(tree.getElseStatement(), at);
        if (condition.isError() || then.isError() || otherwise != null && otherwise.isError()) return Expression.ERROR;

        return new IfStatement(condition, then, otherwise, javac.positionOf(at.path()));
    }

    private Expression branch(StatementTree statement, Scope scope) {
        return statement instanceof BlockTree block ? block(block, scope) : lowerStatement(statement, scope);
    }

    private Expression block(BlockTree block, Scope scope) {
        var blockScope = scope.at(block);
        var lowered = new ArrayList<Expression>();
        var hasError = false;

        for (var statement : block.getStatements()) {
            var loweredStatement = lowerStatement(statement, blockScope);
            if (loweredStatement.isError()) hasError = true;
            lowered.add(loweredStatement);
        }

        return hasError
            ? Expression.ERROR
            : new BlockExpression(lowered, lowered.isEmpty() ? Position.NONE : lowered.getFirst().position());
    }

}
