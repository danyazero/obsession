package ua.danyazero.obsession.analyzer.lowering.style;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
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
    private final Diagnostics diagnostics;

    StyleLowering(
        Javac javac,
        ValueLowering values,
        CssValueLowering styleValues,
        Diagnostics diagnostics
    ) {
        this.diagnostics = diagnostics;
        var matches = new MatchLowering(javac, values, this, diagnostics);
        this.declarations = new DeclarationLowering(javac, values, styleValues, this, matches, diagnostics);
    }

    void lower(LambdaExpressionTree tree, Scope scope, Declarations declarations) {
        lower(tree, scope, new Target(declarations, RuleScope.PLAIN));
    }

    void lower(Tree tree, Scope scope, Target target) {
        if (tree instanceof LambdaExpressionTree lambda) {
            chain(lambda, scope, target);
            return;
        }

        diagnostics.error(scope.path(), ErrorCode.STYLE_UNSUPPORTED, tree);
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