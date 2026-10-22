package ua.danyazero.obsession.analyzer.lowering.style;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.Tree;

import ua.danyazero.obsession.analyzer.CallChainWalker;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.RuleScope;

public class StyleLowering {
    private final DeclarationLowering declarations;
    private final ValueLowering values;
    private final Diagnostics diagnostics;

    StyleLowering(
        Javac javac,
        ValueLowering values,
        CssValueLowering styleValues,
        Diagnostics diagnostics
    ) {
        this.diagnostics = diagnostics;
        this.values = values;
        var matches = new MatchLowering(javac, values, this, diagnostics);
        this.declarations = new DeclarationLowering(javac, values, styleValues, this, matches, diagnostics);
    }

    void lower(LambdaExpressionTree tree, Scope scope, Declarations declarations) {
        lower(tree, scope, new Target(declarations, RuleScope.PLAIN));
    }

    void lower(Tree tree, Scope scope, Target target) {
        switch (tree) {
        	case LambdaExpressionTree lambda -> chain(lambda, scope, target);
            case ConditionalExpressionTree conditional -> conditional(conditional, scope, target);
            case ParenthesizedTree parenthesized -> lower(parenthesized.getExpression(), scope.at(parenthesized.getExpression()), target);
            case LiteralTree literal when literal.getValue() == null -> {}
            default -> diagnostics.error(scope.path(), ErrorCode.STYLE_UNSUPPORTED, tree);
        }
    }

    private void conditional(ConditionalExpressionTree tree, Scope scope, Target target) {
        var condition = values.lower(tree.getCondition(), scope.at(tree.getCondition()));
        if (condition.isError()) return;

        var whenTrue = target.branch();
        lower(tree.getTrueExpression(), scope.at(tree.getTrueExpression()), whenTrue);
        
        var whenFalse = target.branch();
        lower(tree.getFalseExpression(), scope.at(tree.getFalseExpression()), whenFalse);

        target.merge(condition, whenTrue, whenFalse);
    }

    private void chain(LambdaExpressionTree tree, Scope scope, Target target) {
        if (tree.getBody() instanceof BlockTree) {
            diagnostics.error(scope.path(), ErrorCode.STYLE_NOT_A_CHAIN);
            return;
        }

        new CallChainWalker(tree.getBody(), scope) {
			@Override
			protected void next(MethodInvocationTree tree, Scope scope) {
			    declarations.lower(tree, scope, target);			
			}
        }.walk();
    }

}