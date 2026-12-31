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
    private final Diagnostics diagnostics;

    public MountLowering(Javac javac, ValueLowering values, VariableLowering variables, Diagnostics diagnostics) {
        this.javac = javac;
        this.functions = new JsCallLowering(javac, values, variables, diagnostics);
        this.diagnostics = diagnostics;
    }

    Expression lower(ExpressionTree widget, Scope scope) {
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

        return functions.lowerWidget(call, callScope);
    }

    private boolean takes(Element element, MethodInvocationTree call, Scope scope) {
        return !call.getArguments().isEmpty()
               && element.equals(javac.elementOf(scope.at(call.getArguments().getFirst())));
    }
}
