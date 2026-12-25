package ua.danyazero.obsession.analyzer.lowering.style;

import ua.danyazero.obsession.analyzer.lowering.NameChecks;
import java.util.Set;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.VariableElement;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;

import ua.danyazero.obsession.analyzer.CallChainWalker;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

class StyleLowering {
    private final Javac javac;
    private final DeclarationLowering declarations;
    private final ValueLowering values;
    private final Diagnostics diagnostics;
    private final NameChecks names;

    StyleLowering(
        Javac javac,
        ValueLowering values,
        CssValueLowering styleValues,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
        this.names = new NameChecks(javac, diagnostics);
        var matches = new MatchLowering(javac, values, this, diagnostics);
        this.declarations = new DeclarationLowering(javac, values, styleValues, this, matches, diagnostics);
    }

    void lower(Tree tree, Scope scope, Declarations declarations) {
        lower(tree, scope, new Target(declarations, RuleScope.PLAIN, Set.of()));
    }

    void lower(Tree tree, Scope scope, Target target) {
        switch (tree) {
        	case LambdaExpressionTree lambda -> chain(lambda, scope, target);
            case ConditionalExpressionTree conditional -> conditional(conditional, scope, target);
            case IdentifierTree identifier -> reference(identifier, scope, target);
            case MemberSelectTree member -> reference(member, scope, target);
            case ParenthesizedTree parenthesized -> lower(parenthesized.getExpression(), scope.at(parenthesized.getExpression()), target);
            case LiteralTree literal when literal.getValue() == null -> {}
            default -> diagnostics.error(scope.path(), ErrorCode.STYLE_UNSUPPORTED, tree);
        }
    }

    private void reference(Tree tree, Scope scope, Target target) {
        if (!(javac.elementOf(scope) instanceof VariableElement field) || field.getKind() != ElementKind.FIELD) {
            diagnostics.error(scope.path(), ErrorCode.STYLE_UNSUPPORTED, tree);
            return;
        }

        if (!isReachable(field, tree)) {
            diagnostics.error(scope.path(), ErrorCode.STYLE_FIELD_UNREACHABLE, tree);
            return;
        }

        if (target.isExpanding(field)) {
            diagnostics.error(scope.path(), ErrorCode.STYLE_RECURSIVE, tree);
            return;
        }

        var declaration = javac.pathOf(field);
        if (declaration == null
            || !(declaration.getLeaf() instanceof VariableTree variable)
            || !(variable.getInitializer() instanceof LambdaExpressionTree lambda)) {
                
            diagnostics.error(scope.path(), ErrorCode.STYLE_UNSUPPORTED, tree);
            return;
        }

        if (names.reportUnresolved(declaration)) return;

        lower(lambda, scope.at(new TreePath(declaration, lambda)), target.expanding(field));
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

    private static boolean isReachable(VariableElement field, Tree reference) {
        var modifiers = field.getModifiers();
        if (!modifiers.contains(Modifier.FINAL)) return false;

        return modifiers.contains(Modifier.STATIC)
            || reference instanceof IdentifierTree
            || reference instanceof MemberSelectTree member && Javac.isThis(member.getExpression());
    }

}