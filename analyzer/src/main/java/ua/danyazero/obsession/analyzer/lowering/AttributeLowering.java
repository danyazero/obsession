package ua.danyazero.obsession.analyzer.lowering;

import javax.lang.model.element.ExecutableElement;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MethodInvocationTree;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.attributes.AttributeDetails;
import ua.danyazero.obsession.api.attributes.AttributeType;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.EventAttribute;
import ua.danyazero.obsession.blueprint.expression.Expression;

public class AttributeLowering {
    private final Javac javac;
    private final ValueLowering values;
    private final MountLowering mounts;
    private final HandlerLowering handlers;
    private final Diagnostics diagnostics;

    public AttributeLowering(
        Javac javac,
        ValueLowering values,
        HandlerLowering handlers,
        MountLowering mounts,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.handlers = handlers;
        this.mounts = mounts;
        this.diagnostics = diagnostics;
    }

    public Expression lower(MethodInvocationTree invocation, Scope scope) {
        if (!(javac.elementOf(scope) instanceof ExecutableElement method)) {
            return unsupported(invocation, scope);
        }

        var details = method.getAnnotation(AttributeDetails.class);
        if (details == null) return unsupported(invocation, scope);

        if (invocation.getArguments().isEmpty()) return unsupported(invocation, scope);

        var argument = invocation.getArguments().getFirst();

        return switch (details.type()) {
            case EVENT -> event(details, argument, method, scope);
            case STATIC, EFFECT -> attribute(details, argument, scope);
            case WIDGET -> invocation.getArguments().size() == 1
                    ? mounts.lower(argument, scope)
                    : mounts.lower(argument, invocation.getArguments().getLast(), scope);
            default -> unsupported(invocation, scope);
        };
    }

    private Expression event(AttributeDetails details, ExpressionTree tree, ExecutableElement method, Scope scope) {
        var handler = handlers.lowerEvent(tree, method.getParameters().getFirst().asType(), scope);
        if (handler.isError()) return Expression.ERROR;

        return new EventAttribute(details.value(), details.jsValue(), details.delegated(), handler, javac.positionOf(scope.path()));
    }

    private Expression attribute(AttributeDetails details, ExpressionTree tree, Scope scope) {
        var value = values.lower(tree, scope);
        if (value.isError()) return Expression.ERROR;

        return new Attribute(details.value(), details.jsValue(), value, details.kind(), javac.positionOf(scope.path()));
    }

    private Expression unsupported(MethodInvocationTree invocation, Scope scope) {
        return diagnostics.error(scope.path(), ErrorCode.VIEW_ATTRIBUTE_UNSUPPORTED, invocation.getMethodSelect());
    }

    public boolean isStyle(Scope scope) {
        if (!(javac.elementOf(scope) instanceof ExecutableElement method)) return false;

        var details = method.getAnnotation(AttributeDetails.class);

        return details != null && details.type() == AttributeType.STYLE;
    }
    
}