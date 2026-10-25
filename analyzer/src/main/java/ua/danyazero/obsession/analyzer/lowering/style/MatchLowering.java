package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;

import ua.danyazero.obsession.analyzer.CallChainWalker;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.style.CssCase;
import ua.danyazero.obsession.api.style.CssOtherwise;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;

class MatchLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final StyleLowering styles;
    private final Diagnostics diagnostics;

    MatchLowering(
        Javac javac,
        ValueLowering values,
        StyleLowering styles,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.styles = styles;
        this.diagnostics = diagnostics;
    }

    void lower(MethodInvocationTree tree, Scope scope, Target target) {
        var arguments = tree.getArguments();
        var value = values.lower(arguments.get(0), scope.at(arguments.get(0)));
        if (value.isError()) return;

        var casesTree = arguments.get(1);
        if (!(casesTree instanceof LambdaExpressionTree cases) || cases.getBody() instanceof BlockTree) {
                diagnostics.error(scope.advance(casesTree), ErrorCode.STYLE_MATCH_CASES_INVALID, casesTree);
                return;
        }

        new Matching(cases.getBody(), scope.at(cases.getBody()), value, target).start();
    }


	private class Matching extends CallChainWalker {
	    private final Expression value;
	    private final Target target;
		private final Target otherwise;
		
		private final List<Declarations.Case> cases = new ArrayList<>();
        private final Set<String> matched = new HashSet<>();

		public Matching(Tree tree, Scope scope, Expression value, Target target) {
			super(tree, scope);
			this.value = value;
			this.target = target;
			this.otherwise = target.branch();
		}

		@Override
		protected void next(MethodInvocationTree invocation, Scope scope) {
		    var method = javac.methodOf(scope);

			if (method.getAnnotation(CssCase.class) != null) {
			    on(invocation, scope);
			} else if (method.getAnnotation(CssOtherwise.class) == null) {
			    diagnostics.error(scope.path(), ErrorCode.STYLE_MATCH_CASES_INVALID, invocation);
			} else if (invocation != this.tree) {
			    diagnostics.error(scope.path(), ErrorCode.STYLE_MATCH_OTHERWISE_MISPLACED, invocation.getMethodSelect());
			} else {
			    var style = invocation.getArguments().getFirst();
				styles.lower(style, scope.at(style), otherwise);
			}
		}
		
		void start() {
		    this.walk();
            target.mergeCases(cases, otherwise);
        }

		private void on(MethodInvocationTree invocation, Scope scope) {
		    var arguments = invocation.getArguments();
			var trees = arguments.subList(0, arguments.size() - 1);

			var condition = condition(trees, scope);
			if (condition.isEmpty()) return;

			var style = arguments.getLast();
			var branch = target.branch();
			styles.lower(style, scope.at(style), branch);
			
			cases.add(branch.asCase(condition.get()));
		}
		
		private Optional<Expression> condition(List<? extends Tree> constants, Scope scope) {
		    Expression condition = null;
			for (var constant : constants) {
			    var lowered = values.lower(constant, scope.at(constant));
				if (lowered.isError()) continue;
			
				if (!(lowered instanceof EnumConstantExpression enumConstant)) {
				    diagnostics.error(scope.advance(constant), ErrorCode.STYLE_MATCH_CONSTANT_INVALID, constant);
					return Optional.empty();
				} else if (!claim(enumConstant)) {
				    diagnostics.error(scope.advance(constant), ErrorCode.STYLE_MATCH_DUPLICATE_CASE, constant);
					return Optional.empty();
				} 

				var equal = equalTo(enumConstant);
				condition = condition == null ? equal : either(condition, equal);
			}

			return Optional.ofNullable(condition);
		}
		
		private boolean claim(EnumConstantExpression constant) {
            return matched.add(constant.qualifiedName() + "." + constant.constant());
        }
	
		private Expression equalTo(EnumConstantExpression constant) {
            return new BinaryExpression(value, BinaryOperator.EQUAL, constant, value.position());
        }

        private Expression either(Expression left, Expression right) {
            return new BinaryExpression(left, BinaryOperator.OR, right, value.position());
        }
    
	}
	
}