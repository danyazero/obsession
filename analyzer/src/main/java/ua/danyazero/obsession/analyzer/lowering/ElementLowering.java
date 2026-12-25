package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.NewClassTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.elements.ElementFactory;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;

import javax.lang.model.element.ExecutableElement;
import java.util.List;
import java.util.Optional;

public class ElementLowering {
    private final Javac javac;
    private final ViewLowering views;
    private final AttributesLowering attributes;

    public ElementLowering(Javac javac,
                           ViewLowering views,
                           AttributesLowering attributes) {
        this.javac = javac;
        this.views = views;
        this.attributes = attributes;
    }

    public Expression lower(MethodInvocationTree invocation, ElementFactory factory, Scope scope) {
        var elementScope = scope.at(invocation);
        var arguments = invocation.getArguments();
        var element = ElementNode.builder(factory.value(), factory.kind(), javac.positionOf(elementScope.path()));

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
                .map(it -> isText(it, elementScope.at(it))
                        ? views.lowerText(it, elementScope)
                        : views.lower(it, elementScope))
                .toList();
    }

    private static List<? extends ExpressionTree> childrenOf(List<? extends ExpressionTree> arguments) {
        return attributeLambdaOf(arguments).isPresent() ? arguments.subList(1, arguments.size()) : arguments;
    }

    private static Optional<LambdaExpressionTree> attributeLambdaOf(List<? extends ExpressionTree> arguments) {
        return !arguments.isEmpty() && arguments.getFirst() instanceof LambdaExpressionTree lambda
                ? Optional.of(lambda) : Optional.empty();
    }

    private boolean isText(ExpressionTree child, Scope at) {
        return javac.isString(at) && (javac.isResolved(at) || !isView(child, at));
    }

    private boolean isView(ExpressionTree child, Scope at) {
        return child instanceof NewClassTree
               || child instanceof MethodInvocationTree
                  && javac.elementOf(at) instanceof ExecutableElement method
                  && method.getAnnotation(ElementFactory.class) != null;
    }

}
