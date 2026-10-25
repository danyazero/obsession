package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import java.util.ArrayList;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;

public class StatementLowering {

    private final ValueLowering values;
    private final Diagnostics diagnostics;

    public StatementLowering(
        ValueLowering values,
        Diagnostics diagnostics
    ) {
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
            default -> diagnostics.error(scope.advance(statement), ErrorCode.STMT_UNSUPPORTED, statement.getKind());
        };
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
