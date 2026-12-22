package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CatchTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TryTree;
import com.sun.source.tree.VariableTree;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.UnionType;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.CatchClause;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.IfStatement;
import ua.danyazero.obsession.blueprint.expression.LocalDeclaration;
import ua.danyazero.obsession.blueprint.expression.ReturnStatement;
import ua.danyazero.obsession.blueprint.expression.TryStatement;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

public class StatementLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final RunLowering runs;
    private final Diagnostics diagnostics;

    public StatementLowering(
        Javac javac,
        ValueLowering values,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
        this.runs = new RunLowering(javac, values, diagnostics);
    }

    public Expression lower(Tree tree, Scope scope) {
        if (tree instanceof BlockTree block) return block(block, scope);
        return runs.lower(tree, scope).orElseGet(() -> values.lower(tree, scope));
    }

    private Expression lowerStatement(StatementTree statement, Scope scope) {
        return switch (statement) {
            case ExpressionStatementTree expression ->
                    runs.lower(expression, scope).orElseGet(() -> values.lower(expression.getExpression(), scope.at(expression)));
            case VariableTree local -> runs.lower(local, scope).orElseGet(() -> local(local, scope));
            case IfTree condition -> condition(condition, scope);
            case ReturnTree returned -> returned(returned, scope);
            case TryTree attempt -> attempt(attempt, scope);
            default -> diagnostics.error(scope.advance(statement), ErrorCode.STMT_UNSUPPORTED, statement.getKind());
        };
    }

    private Expression returned(ReturnTree tree, Scope scope) {
        var at = scope.at(tree);
        var value = tree.getExpression() == null ? null : values.lowerAssigned(tree.getExpression(), javac.enclosingMethodOf(at.path()).getReturnType(), at);
        if (value != null && value.isError()) return Expression.ERROR;

        return new ReturnStatement(value, javac.positionOf(at.path()));
    }

    private Expression local(VariableTree tree, Scope scope) {
        var at = scope.at(tree);
        var initializer = tree.getInitializer();
        var value = initializer == null ? null : values.lowerAssigned(initializer, javac.typeOf(at), at);
        if (value != null && value.isError()) return Expression.ERROR;
        if (!(values.lower(tree, scope) instanceof VariableExpression variable)) return Expression.ERROR;

        return new LocalDeclaration(variable, javac.printedName(javac.typeOf(at)), value, javac.positionOf(at.path()));
    }

    private Expression condition(IfTree tree, Scope scope) {
        var at = scope.at(tree);
        var conditionTree = tree.getCondition() instanceof ParenthesizedTree parenthesized
                ? parenthesized.getExpression()
                : tree.getCondition();
        var condition = values.lowerUnboxed(conditionTree, at);
        var then = branch(tree.getThenStatement(), at);
        var otherwise = tree.getElseStatement() == null ? null : branch(tree.getElseStatement(), at);
        if (condition.isError() || then.isError() || otherwise != null && otherwise.isError()) return Expression.ERROR;

        return new IfStatement(condition, then, otherwise, javac.positionOf(at.path()));
    }

    private Expression branch(StatementTree statement, Scope scope) {
        return statement instanceof BlockTree block ? block(block, scope) : lowerStatement(statement, scope);
    }

    private Expression attempt(TryTree tree, Scope scope) {
        var at = scope.at(tree);
        if (!tree.getResources().isEmpty()) {
            return diagnostics.error(at.path(), ErrorCode.STMT_UNSUPPORTED, "a try with resources");
        }

        var body = block(tree.getBlock(), at);
        var hasError = false;
        var catches = new ArrayList<CatchClause>();
        for (var clause : tree.getCatches()) {
            var lowered = catchClause(clause, at);
            if (lowered.isEmpty()) hasError = true;
            lowered.ifPresent(catches::add);
        }
        var finallyBlock = tree.getFinallyBlock() == null ? null : block(tree.getFinallyBlock(), at);
        if (hasError || !(body instanceof BlockExpression attemptBlock)) return Expression.ERROR;

        var position = javac.positionOf(at.path());
        if (finallyBlock == null) return new TryStatement(attemptBlock, catches, null, position);

        return finallyBlock instanceof BlockExpression finished
            ? new TryStatement(attemptBlock, catches, finished, position)
            : Expression.ERROR;
    }

    private Optional<CatchClause> catchClause(CatchTree tree, Scope scope) {
        var at = scope.at(tree);
        var parameter = values.lower(tree.getParameter(), at);
        var body = block(tree.getBlock(), at);
        if (!(parameter instanceof VariableExpression variable) || !(body instanceof BlockExpression clauseBody)) {
            return Optional.empty();
        }

        var types = typesOf(javac.typeOf(at.at(tree.getParameter())));
        return Optional.of(new CatchClause(types, variable, clauseBody, javac.positionOf(at.path())));
    }

    private List<String> typesOf(TypeMirror caught) {
        if (caught instanceof UnionType union) return union.getAlternatives().stream().map(javac::binaryName).toList();

        return List.of(javac.binaryName(caught));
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
