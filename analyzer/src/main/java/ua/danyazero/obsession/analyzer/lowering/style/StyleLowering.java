package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;

import ua.danyazero.obsession.analyzer.CallChainWalker;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.api.style.CssCondition;
import ua.danyazero.obsession.api.style.CssCustom;
import ua.danyazero.obsession.api.style.CssGroup;
import ua.danyazero.obsession.api.style.CssGroupState;
import ua.danyazero.obsession.api.style.CssInclude;
import ua.danyazero.obsession.api.style.CssProperty;
import ua.danyazero.obsession.api.style.CssPseudo;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

public class StyleLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final CssValueLowering styleValues;
    private final Diagnostics diagnostics;

    StyleLowering(
        Javac javac,
        ValueLowering values,
        CssValueLowering styleValues,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.styleValues = styleValues;
        this.diagnostics = diagnostics;
    }

    void lower(LambdaExpressionTree tree, Scope scope, Declarations declarations) {
        lower(tree, scope, new Target(declarations, RuleScope.PLAIN));

    }

    private void lower(Tree tree, Scope scope, Target target) {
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

        new Chain(tree.getBody(), scope, target).walk();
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
        private final Target target;

        Chain(Tree body, Scope scope, Target target) {
            super(body, scope);
            this.target = target;
        }

		@Override
		protected void next(MethodInvocationTree tree, Scope scope) {
		    var method = javac.methodOf(scope);

			var property = method.getAnnotation(CssProperty.class);
			if (property != null) {
			    property(property, tree, scope);
				return;
			}

			var pseudo = method.getAnnotation(CssPseudo.class);
			if (pseudo != null) {
			    pseudo(pseudo, tree, scope);
				return;
			}

			if (method.getAnnotation(CssCondition.class) != null) {
			    when(tree, scope);
				return;
			}

			if (method.getAnnotation(CssCustom.class) != null) {
			    custom(tree, scope);
				return;
			}

			var groupState = method.getAnnotation(CssGroupState.class);
			if (groupState != null) {
			    groupState(groupState, tree, scope);
				return;
			}

			if (method.getAnnotation(CssGroup.class) != null) {
			    group(tree, scope);
				return;
			}

			if (method.getAnnotation(CssInclude.class) != null) {
			    include(tree, scope);
				return;
			}

			diagnostics.error(scope.path(), ErrorCode.STYLE_DECLARATION_UNSUPPORTED, method.getSimpleName().toString());
		}

		private void group(MethodInvocationTree invocation, Scope scope) {
		    if (!target.isUnconditionalRoot()) {
				diagnostics.error(scope.path(), ErrorCode.STYLE_GROUP_CONDITIONAL, invocation);
				return;
			}

			var name = groupName(invocation.getArguments().getFirst(), scope);
			if (name != null) target.mark(name);
		}

		private void groupState(CssGroupState state, MethodInvocationTree tree, Scope scope) {
		    if (!target.isPlain()) {
				diagnostics.error(scope.path(), ErrorCode.STYLE_NESTED_SELECTOR, tree.getMethodSelect());
				return;
			}

			var name = groupName(tree.getArguments().getFirst(), scope);
			if (name == null) return;

			var style = tree.getArguments().getLast();
			lower(style, scope.at(style), target.within(new RuleScope.Grouped("." + name, state.value(), state.order())));
        }

        private String groupName(ExpressionTree group, Scope scope) {
            var at = scope.at(group);
            if (javac.elementOf(at) instanceof VariableElement field
                && field.getKind() == ElementKind.FIELD
                && field.getModifiers().containsAll(Set.of(Modifier.STATIC, Modifier.FINAL))
                && javac.isGroup(field.asType())
                && field.getEnclosingElement() instanceof TypeElement owner
            ) {
                return StyleRuleRegistry.group(owner.getQualifiedName() + "." + field.getSimpleName());
            }
            
            diagnostics.error(at.path(), ErrorCode.STYLE_GROUP_INVALID, group);
			return null;
		}

		private void include(MethodInvocationTree tree, Scope scope) {
    		for (var style : tree.getArguments()) {
    		    lower(style, scope.at(style), target);
    		}
		}

		private void when(MethodInvocationTree tree, Scope scope) {
    		var arguments = tree.getArguments();
    		var condition = values.lower(arguments.get(0), scope.at(arguments.get(0)));
            if (condition.isError()) return;

            var whenTrue = target.branch();
            lower(arguments.get(1), scope.at(arguments.get(1)), whenTrue);

            var whenFalse = target.branch();
            if (arguments.size() > 2) {
                lower(arguments.get(2), scope.at(arguments.get(2)), whenFalse);
            }
		
            target.merge(condition, whenTrue, whenFalse);
		}

		private void pseudo(CssPseudo pseudo, MethodInvocationTree tree, Scope scope) {
    		if (!target.isPlain()) {
    		    diagnostics.error(scope.path(), ErrorCode.STYLE_NESTED_SELECTOR, tree.getMethodSelect());
    			return;
    		}

            var argument = tree.getArguments().getFirst();
            lower(argument, scope.at(argument), target.within(new RuleScope.Pseudo(pseudo.value(), pseudo.order())));
		}

		private void custom(MethodInvocationTree invocation, Scope scope) {
    		var nameTree = invocation.getArguments().get(0);
    		var valueTree = invocation.getArguments().get(1);
    		var name = styleValues.lower(nameTree, scope.at(nameTree));
    		var value = styleValues.lower(valueTree, scope.at(valueTree));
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

			target.set(Concat.textOf(property), value, List.of());
		}

		private void property(CssProperty property, MethodInvocationTree invocation, Scope scope) {
            var arguments = invocation.getArguments().stream()
                .map(it -> styleValues.lower(it, scope.at(it)))
                .toList();
            
            if (arguments.stream().anyMatch(Expression::isError)) return;

            target.set(
                property.value(),
                joined(arguments, property.separator()),
                List.of(property.longhands())
            );
                            
        }
    }
	
}