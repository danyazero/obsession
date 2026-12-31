package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.NewClassTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.elements.ElementFactory;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.TextNode;

import javax.lang.model.element.ExecutableElement;
import java.util.List;
import java.util.Optional;

public class ElementLowering {
    private final Javac javac;
    private final ViewLowering views;
    private final AttributesLowering attributes;
    private final Diagnostics diagnostics;

    public ElementLowering(Javac javac,
                           ViewLowering views,
                           AttributesLowering attributes,
                           Diagnostics diagnostics) {
        this.javac = javac;
        this.views = views;
        this.attributes = attributes;
        this.diagnostics = diagnostics;
    }

    public Expression lower(MethodInvocationTree invocation, ElementFactory factory, Scope scope) {
        var elementScope = scope.at(invocation);
        var arguments = invocation.getArguments();
        var element = ElementNode.builder(factory.value(), factory.kind(), javac.positionOf(elementScope.path()));

        var given = lowerAttributes(arguments, elementScope);
        given.ifPresent(it -> it.apply(element));

        var children = lowerChildren(arguments, elementScope);
        if (children.stream().anyMatch(Expression::isError)) return Expression.ERROR;

        if (given.isPresent() && given.get().mount() != null) {
            var elementChildren = childrenOf(arguments);
            for (int i = 0; i < children.size(); i++) {
                if (!isConstant(children.get(i))) {
                    var child = elementChildren.get(i);

                    return diagnostics.error(elementScope.advance(child), ErrorCode.JS_WIDGET_CHILD, child);
                }
            }
        }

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

    private static boolean isConstant(Expression child) {
        return switch (child) {
            case TextNode text -> text.isStatic();
            case ElementNode element -> element.events().isEmpty()
                    && element.mount() == null
                    && element.attributes().stream().map(Attribute::value).allMatch(ElementLowering::isConstantValue)
                    && element.styles().stream().map(StyleVariable::value).allMatch(ElementLowering::isConstantValue)
                    && element.children().stream().allMatch(ElementLowering::isConstant);
            default -> false;
        };
    }

    private static boolean isConstantValue(Expression value) {
        return value instanceof LiteralExpression || value instanceof EnumConstantExpression;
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
