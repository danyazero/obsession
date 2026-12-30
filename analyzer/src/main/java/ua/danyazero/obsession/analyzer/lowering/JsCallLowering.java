package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.js.JsFunction;
import ua.danyazero.obsession.api.js.JsModule;
import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ClientCall;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.IsomorphicCall;

import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import java.util.ArrayList;
import java.util.Optional;

class JsCallLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final Diagnostics diagnostics;

    JsCallLowering(Javac javac, ValueLowering values, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
    }

    Expression lower(MethodInvocationTree invocation, Scope scope) {
        var method = javac.methodOf(scope);
        var isClient = isClientFunction(method);
        if (isClient && !scope.inHandler()) {
            return diagnostics.error(scope.path(), ErrorCode.JS_FUNCTION_OUTSIDE_HANDLER, nameOf(method));
        }

        var function = functionOf(method, scope);
        if (function.isEmpty()) return Expression.ERROR;

        var arguments = new ArrayList<Expression>();
        for (int i = 0; i < invocation.getArguments().size(); i++) {
            var value = values.lowerAssigned(invocation.getArguments().get(i), method.getParameters().get(i).asType(), scope);
            if (value.isError()) return Expression.ERROR;

            arguments.add(value);
        }

        var export = scope.owner().useFunction(function.get());
        var position = javac.positionOf(scope.path());

        return isClient
                ? new ClientCall(export, arguments, position)
                : new IsomorphicCall(export, ownerOf(method), method.getSimpleName().toString(), arguments, position);
    }

    static boolean isFunction(Element element) {
        return element instanceof ExecutableElement method && method.getAnnotation(JsFunction.class) != null;
    }

    static boolean isClientFunction(Element element) {
        return isFunction(element) && element.getModifiers().contains(Modifier.NATIVE);
    }

    static String nameOf(Element function) {
        return function.getEnclosingElement().getSimpleName() + "." + function.getSimpleName();
    }

    private static String ownerOf(ExecutableElement method) {
        return ((TypeElement) method.getEnclosingElement()).getQualifiedName().toString();
    }

    private Optional<JsExport> functionOf(ExecutableElement method, Scope scope) {
        var module = method.getEnclosingElement().getAnnotation(JsModule.class);
        var isStatic = method.getModifiers().contains(Modifier.STATIC);
        if (module != null && JsModuleChecks.isPath(module.value()) && isStatic && !method.isVarArgs()) {
            return Optional.of(new JsExport(module.value(), JsModuleChecks.exportOf(method)));
        }
        if (javac.pathOf(method) == null) {
            diagnostics.error(scope.path(), ErrorCode.JS_FUNCTION_INVALID, nameOf(method));
        }

        return Optional.empty();
    }
}
