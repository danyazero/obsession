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
import ua.danyazero.obsession.api.style.CssCustom;
import ua.danyazero.obsession.api.style.CssProperty;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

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

			if (method.getAnnotation(CssCustom.class) != null) {
			    custom(tree, scope);
				return;
			}

			diagnostics.error(scope.path(), ErrorCode.STYLE_DECLARATION_UNSUPPORTED, method.getSimpleName().toString());
		}

		private void custom(MethodInvocationTree invocation, Scope scope) {
    		var nameTree = invocation.getArguments().get(0);
    		var valueTree = invocation.getArguments().get(1);
    		var name = values.lower(nameTree, scope.at(nameTree));
    		var value = values.lower(valueTree, scope.at(valueTree));
    		if (name.isError() || value.isError()) return;
    
    		if (!(name instanceof LiteralExpression property) 
    	        || property.kind() != LiteralKind.STRING 
    			|| CssValueLowering.mismatches(CssCustom.PROPERTY, property)) {
                diagnostics.error(scope.advance(nameTree), ErrorCode.STYLE_CUSTOM_PROPERTY_INVALID, nameTree);
                return;
			}

			if (CssValueLowering.mismatches(CssCustom.VALUE, value)) {
		    	diagnostics.error(scope.advance(valueTree), ErrorCode.STYLE_VALUE_PATTERN_MISMATCH, valueTree, CssCustom.VALUE);
                return;
			}

			declarations.set(new Key(RuleScope.PLAIN, Concat.textOf(property)), value, List.of());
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