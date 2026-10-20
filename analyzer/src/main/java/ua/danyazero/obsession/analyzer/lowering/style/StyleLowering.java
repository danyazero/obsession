package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.ArrayList;
import java.util.List;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;

import ua.danyazero.obsession.analyzer.CallChainWalker;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.style.Declarations.Key;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.api.style.CssProperty;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.expression.Expression;

public class StyleLowering {

    private final Javac javac;
    private final CssValueLowering values;
    private final Diagnostics diagnostics;

    StyleLowering(
        Javac javac,
        CssValueLowering values,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
    }

    void lower(LambdaExpressionTree tree, Scope scope, Declarations declarations) {
        if (tree.getBody() instanceof BlockTree) {
            diagnostics.error(scope.path(), ErrorCode.STYLE_NOT_A_CHAIN);
            return;
        }

        new Chain(tree.getBody(), scope, declarations).walk();
    }

    private static Expression joined(List<Expression> arguments, String separator) {
        var pieces = new ArrayList<Expression>();
        for (var argument : arguments) {
            if (!pieces.isEmpty()) pieces.add(Concat.string(separator));
            pieces.add(argument);
        }

        return Concat.join(pieces);
    }

    private class Chain extends CallChainWalker {
        private final Declarations declarations;

        Chain(Tree body, Scope scope, Declarations declarations) {
            super(body, scope);
            this.declarations = declarations;
        }

		@Override
		protected void next(MethodInvocationTree tree, Scope scope) {
		    var method = javac.methodOf(scope);

			var property = method.getAnnotation(CssProperty.class);
			if (property != null) {
			    property(property, tree, scope);
				return;
			}

			diagnostics.error(scope.path(), ErrorCode.STYLE_DECLARATION_UNSUPPORTED, method.getSimpleName().toString());
		}

		private void property(CssProperty property, MethodInvocationTree invocation, Scope scope) {
            var arguments = invocation.getArguments().stream()
                .map(it -> values.lower(it, scope.at(it)))
                .toList();
            
            if (arguments.stream().anyMatch(Expression::isError)) return;

            declarations.set(
                new Key(RuleScope.PLAIN, property.value()),
                joined(arguments, property.separator()),
                List.of(property.longhands())
            );
                            
        }
    }

	
}