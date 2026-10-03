package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.api.elements.ElementFactory;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.TextNode;

import java.util.List;
import java.util.Optional;

public class ElementLowering {
    private final Javac javac;
    private final ViewLowerer views;
    private final ValueLowering values;
    private final AttributesLowering attributes;
    private final Diagnostics diagnostics;

    public ElementLowering(Javac javac, ViewLowerer views, ValueLowering values,
                           AttributesLowering attributes, Diagnostics diagnostics) {
        this.javac = javac;
        this.views = views;
        this.values = values;
        this.attributes = attributes;
        this.diagnostics = diagnostics;
    }

    public Expression lower(MethodInvocationTree invocation, ElementFactory factory, Scope scope) {
        var elementScope = scope.at(invocation);
        var arguments = invocation.getArguments();
        var element = ElementNode.builder(factory.value(), factory.kind());

        lowerAttributes(arguments, elementScope)
                        .ifPresent(it -> it.apply(element));

        var children = lowerChildren(arguments, elementScope);
        if (children.stream().anyMatch(Expression::isError)) return Expression.ERROR;

        children.forEach(element::addChild);

        return element.build();
    }

    private Optional<ElementAttributes> lowerAttributes(List<? extends ExpressionTree> arguments, Scope elementScope) {
        return attributeLambdaOf(arguments)
                .map(it -> attributes.lower(it, elementScope))
                .filter(it -> it != ElementAttributes.EMPTY);
    }

    private List<Expression> lowerChildren(List<? extends ExpressionTree> arguments, Scope elementScope) {
        return childrenOf(arguments).stream()
                .map(it -> child(it, elementScope))
                .toList();
    }

    private Expression child(ExpressionTree argument, Scope scope) {
        return switch (argument) {
            case MethodInvocationTree invocation -> views.lower(invocation, scope);
            case ConditionalExpressionTree conditional -> conditionalChild(conditional, scope);
            default -> unsupportedChild(argument, scope);
        };
    }

    private Expression conditionalChild(ConditionalExpressionTree conditional, Scope scope) {
        var conditionalScope = scope.at(conditional);
        var condition = values.lower(conditional.getCondition(), conditionalScope);
        var whenTrue = branch(conditional.getTrueExpression(), conditionalScope);
        var whenFalse = branch(conditional.getFalseExpression(), conditionalScope);

        if (condition.isError() || whenTrue.isError() || whenFalse.isError()) return Expression.ERROR;

        if (whenTrue instanceof TextNode(Expression text)
            && whenFalse instanceof TextNode(Expression otherText))
            return new TextNode(new ConditionExpression(condition, text, otherText));

        return new ConditionExpression(condition, whenTrue, whenFalse);
    }

    private Expression unsupportedChild(ExpressionTree argument, Scope scope) {
        var childScope = scope.at(argument);

        return diagnostics.error(childScope.path(), ErrorCode.VIEW_CHILD_UNSUPPORTED, javac.typeOf(childScope));
    }

    private Expression branch(ExpressionTree branch, Scope scope) {
        return isNull(branch) ? values.lower(branch, scope) : child(branch, scope);
    }

    private static List<? extends ExpressionTree> childrenOf(List<? extends ExpressionTree> arguments) {
        return attributeLambdaOf(arguments).isPresent() ? arguments.subList(1, arguments.size()) : arguments;
    }

    private static Optional<LambdaExpressionTree> attributeLambdaOf(List<? extends ExpressionTree> arguments) {
        return !arguments.isEmpty() && arguments.getFirst() instanceof LambdaExpressionTree lambda
                ? Optional.of(lambda) : Optional.empty();
    }

    private static boolean isNull(ExpressionTree tree) {
        return tree.getKind() == Tree.Kind.NULL_LITERAL;
    }

}
