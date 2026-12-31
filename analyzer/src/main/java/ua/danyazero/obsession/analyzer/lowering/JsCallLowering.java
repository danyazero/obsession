package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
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
import ua.danyazero.obsession.blueprint.expression.WidgetCall;
import ua.danyazero.obsession.blueprint.expression.WidgetMount;

import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeMirror;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

class JsCallLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final HandlerLowering handlers;
    private final Diagnostics diagnostics;

    JsCallLowering(Javac javac, ValueLowering values, VariableLowering variables, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
        this.handlers = new HandlerLowering(javac, values, variables, new StatementLowering(javac, values, diagnostics), diagnostics);
    }

    Expression lower(MethodInvocationTree invocation, Scope scope) {
        var method = javac.methodOf(scope);
        if (isWidgetFunction(method)) {
            return diagnostics.error(scope.path(), ErrorCode.JS_WIDGET_OUTSIDE_MOUNT, nameOf(method));
        }

        var isClient = isClientFunction(method);
        if (isClient && !scope.inHandler()) {
            return diagnostics.error(scope.path(), ErrorCode.JS_FUNCTION_OUTSIDE_HANDLER, nameOf(method));
        }

        var function = functionOf(method, scope);
        if (function.isEmpty()) return Expression.ERROR;

        var arguments = arguments(invocation, method, method.asType(), 0, scope);
        if (arguments.isEmpty()) return Expression.ERROR;

        var export = scope.owner().useFunction(function.get());
        var position = javac.positionOf(scope.path());

        return isClient
                ? new ClientCall(export, arguments.get(), position)
                : new IsomorphicCall(export, ownerOf(method), method.getSimpleName().toString(), arguments.get(), position);
    }

    Expression lowerWidget(MethodInvocationTree invocation, String ref, Scope scope) {
        var method = javac.methodOf(scope);
        var function = functionOf(method, scope);
        if (function.isEmpty()) return Expression.ERROR;

        var arguments = arguments(invocation, method, method.asType(), 1, scope);
        if (arguments.isEmpty()) return Expression.ERROR;

        return new WidgetMount(scope.owner().useFunction(function.get()), arguments.get(), ref, javac.positionOf(scope.path()));
    }

    Expression lowerWidgetCall(MethodInvocationTree invocation, Expression widget, TypeMirror type, Scope scope) {
        var method = javac.methodOf(scope);
        if (!JsModuleChecks.isWidgetMethod(method)) {
            return javac.pathOf(method) == null
                    ? diagnostics.error(scope.path(), ErrorCode.JS_WIDGET_METHOD_INVALID, nameOf(method))
                    : Expression.ERROR;
        }

        return arguments(invocation, method, javac.memberTypeOf(type, method), 0, scope)
                .<Expression>map(it -> new WidgetCall(widget, method.getSimpleName().toString(), it, javac.positionOf(scope.path())))
                .orElse(Expression.ERROR);
    }

    boolean isWidgetFunction(Element element) {
        return isClientFunction(element) && javac.isWidget(((ExecutableElement) element).getReturnType());
    }

    private Optional<List<Expression>> arguments(MethodInvocationTree invocation, ExecutableElement method, TypeMirror type, int from, Scope scope) {
        if (!(type instanceof ExecutableType signature)) return Optional.empty();

        var arguments = new ArrayList<Expression>();
        for (int i = from; i < invocation.getArguments().size(); i++) {
            var value = argument(invocation.getArguments().get(i), method.getParameters().get(i), signature.getParameterTypes().get(i), scope);
            if (value.isError()) return Optional.empty();

            arguments.add(value);
        }

        return Optional.of(arguments);
    }

    private Expression argument(ExpressionTree tree, VariableElement parameter, TypeMirror type, Scope scope) {
        if (javac.typeOf(type).flatMap(javac::singleAbstractMethod).isEmpty()) {
            return values.lowerAssigned(tree, type, scope);
        }

        var at = scope.advance(tree);
        if (Uses.any(javac, scope.dependencies(), at)) {
            return diagnostics.error(at, ErrorCode.JS_FUNCTION_CALLBACK_DEPENDENCY,
                    parameter.getSimpleName(), nameOf(parameter.getEnclosingElement()));
        }

        return handlers.lowerEvent(tree, type, scope);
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
