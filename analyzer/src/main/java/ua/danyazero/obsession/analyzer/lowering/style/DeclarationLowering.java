package ua.danyazero.obsession.analyzer.lowering.style;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.Concat;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.style.CssCondition;
import ua.danyazero.obsession.api.style.CssCustom;
import ua.danyazero.obsession.api.style.CssGroup;
import ua.danyazero.obsession.api.style.CssGroupState;
import ua.danyazero.obsession.api.style.CssInclude;
import ua.danyazero.obsession.api.style.CssMatch;
import ua.danyazero.obsession.api.style.CssProperty;
import ua.danyazero.obsession.api.style.CssPseudo;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

class DeclarationLowering {
    private final Javac javac;
    private final ValueLowering values;
    private final StyleLowering styles;
    private final MatchLowering matches;
    private final CssValueLowering styleValues;
    private final Diagnostics diagnostics;

    DeclarationLowering(
        Javac javac,
        ValueLowering values,
        CssValueLowering styleValues,
        StyleLowering styles,
        MatchLowering matches,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.styles = styles;
        this.matches = matches;
        this.styleValues = styleValues;
        this.diagnostics = diagnostics;
    }

    void lower(MethodInvocationTree tree, Scope scope, Target target) {
        var method = javac.methodOf(scope);
        
		var property = method.getAnnotation(CssProperty.class);
		if (property != null) {
		    property(property, tree, scope, target);
			return;
		}
    
		var pseudo = method.getAnnotation(CssPseudo.class);
		if (pseudo != null) {
		    pseudo(pseudo, tree, scope, target);
			return;
		}
    
		if (method.getAnnotation(CssCondition.class) != null) {
		    when(tree, scope, target);
			return;
		}
    
		if (method.getAnnotation(CssCustom.class) != null) {
		    custom(tree, scope, target);
			return;
		}
    
		var groupState = method.getAnnotation(CssGroupState.class);
		if (groupState != null) {
		    groupState(groupState, tree, scope, target);
			return;
		}
    
		if (method.getAnnotation(CssGroup.class) != null) {
		    group(tree, scope, target);
			return;
		}
    
		if (method.getAnnotation(CssInclude.class) != null) {
		    include(tree, scope, target);
			return;
		}

		if (method.getAnnotation(CssMatch.class) != null) {
    		matches.lower(tree, scope, target);
		    return;
		}
    
		diagnostics.error(scope.path(), ErrorCode.STYLE_DECLARATION_UNSUPPORTED, method.getSimpleName().toString());
    }

    private void group(MethodInvocationTree invocation, Scope scope, Target target) {
	    if (!target.isUnconditionalRoot()) {
			diagnostics.error(scope.path(), ErrorCode.STYLE_GROUP_CONDITIONAL, invocation);
			return;
		}

		var name = groupName(invocation.getArguments().getFirst(), scope);
		if (name != null) target.mark(name);
	}

	private void groupState(CssGroupState state, MethodInvocationTree tree, Scope scope, Target target) {
	    if (!target.isPlain()) {
			diagnostics.error(scope.path(), ErrorCode.STYLE_NESTED_SELECTOR, tree.getMethodSelect());
			return;
		}

		var name = groupName(tree.getArguments().getFirst(), scope);
		if (name == null) return;

		var style = tree.getArguments().getLast();
		styles.lower(style, scope.at(style), target.within(new RuleScope.Grouped("." + name, state.value(), state.order())));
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

	private void include(MethodInvocationTree tree, Scope scope, Target target) {
  		for (var style : tree.getArguments()) {
  		    styles.lower(style, scope.at(style), target);
  		}
	}

	private void when(MethodInvocationTree tree, Scope scope, Target target) {
  		var arguments = tree.getArguments();
  		var condition = values.lower(arguments.get(0), scope.at(arguments.get(0)));
        if (condition.isError()) return;

        var whenTrue = target.branch();
        styles.lower(arguments.get(1), scope.at(arguments.get(1)), whenTrue);

        var whenFalse = target.branch();
        if (arguments.size() > 2) {
            styles.lower(arguments.get(2), scope.at(arguments.get(2)), whenFalse);
        }

        target.merge(condition, whenTrue, whenFalse);
	}

	private void pseudo(CssPseudo pseudo, MethodInvocationTree tree, Scope scope, Target target) {
  		if (!target.isPlain()) {
  		    diagnostics.error(scope.path(), ErrorCode.STYLE_NESTED_SELECTOR, tree.getMethodSelect());
 			return;
  		}

        var argument = tree.getArguments().getFirst();
        styles.lower(argument, scope.at(argument), target.within(new RuleScope.Pseudo(pseudo.value(), pseudo.order())));
	}

	private void custom(MethodInvocationTree invocation, Scope scope, Target target) {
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

	private void property(CssProperty property, MethodInvocationTree invocation, Scope scope, Target target) {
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
    
    private static Expression joined(List<Expression> arguments, String separator) {
        var pieces = new ArrayList<Expression>();
        for (var argument : arguments) {
            if (!pieces.isEmpty()) pieces.add(Concat.string(separator));
            pieces.add(argument);
        }

        return Concat.join(pieces);
    }
    
}