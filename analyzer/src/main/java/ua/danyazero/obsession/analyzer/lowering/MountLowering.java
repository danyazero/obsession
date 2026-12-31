package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;

import javax.lang.model.element.Element;
import java.util.Set;

public class MountLowering {

    private final Javac javac;
    private final JsCallLowering functions;
    private final WidgetRefLowering refs;
    private final Diagnostics diagnostics;

    public MountLowering(Javac javac, ValueLowering values, VariableLowering variables, Diagnostics diagnostics) {
        this.javac = javac;
        this.functions = new JsCallLowering(javac, values, variables, diagnostics);
        this.refs = new WidgetRefLowering(javac, diagnostics);
        this.diagnostics = diagnostics;
    }

    Expression lower(ExpressionTree widget, Scope scope) {
        return mount(null, widget, scope);
    }

    Expression lower(ExpressionTree ref, ExpressionTree widget, Scope scope) {
        var name = refs.nameOf(ref, scope);
        if (name.isEmpty()) return Expression.ERROR;

        var isFirst = scope.owner().mountWidget(name.get());
        if (scope.inList()) {
            return diagnostics.error(scope.advance(ref), ErrorCode.JS_WIDGET_REF_IN_LIST, name.get());
        }
        if (!isFirst) {
            return diagnostics.error(scope.advance(ref), ErrorCode.JS_WIDGET_REF_REPEATED, name.get());
        }

        return mount(name.get(), widget, scope);
    }

    private Expression mount(String ref, ExpressionTree widget, Scope scope) {
        var at = scope.at(widget);
        if (!(widget instanceof LambdaExpressionTree lambda && lambda.getBody() instanceof MethodInvocationTree call)) {
            return diagnostics.error(at.path(), ErrorCode.JS_WIDGET_CALL, widget);
        }

        var callScope = at.at(call);
        var element = javac.elementOf(at.at(lambda.getParameters().getFirst()));
        if (!functions.isWidgetFunction(javac.elementOf(callScope)) || !takes(element, call, callScope)) {
            return diagnostics.error(callScope.path(), ErrorCode.JS_WIDGET_CALL, call);
        }

        for (var argument : call.getArguments().subList(1, call.getArguments().size())) {
            var path = callScope.advance(argument);
            if (Uses.any(javac, Set.of(element), path)) {
                return diagnostics.error(path, ErrorCode.JS_WIDGET_ELEMENT, argument, element.getSimpleName());
            }
        }

        return functions.lowerWidget(call, ref, callScope);
    }

    private boolean takes(Element element, MethodInvocationTree call, Scope scope) {
        return !call.getArguments().isEmpty()
               && element.equals(javac.elementOf(scope.at(call.getArguments().getFirst())));
    }
}
