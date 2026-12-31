package ua.danyazero.obsession.analyzer.lowering;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;

import ua.danyazero.obsession.analyzer.CrossingValues;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.js.JsFunction;
import ua.danyazero.obsession.api.js.JsModule;
import ua.danyazero.obsession.api.js.Side;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

import java.util.Set;
import java.util.regex.Pattern;

public final class JsModuleChecks {

    private static final Pattern PATH = Pattern.compile("[a-z0-9-]+/[A-Za-z0-9_-][A-Za-z0-9._-]*\\.js");
    private static final Pattern EXPORT = Pattern.compile("[\\p{javaUnicodeIdentifierStart}$_][\\p{javaUnicodeIdentifierPart}$]*");
    private static final Set<String> RESERVED = Set.of("update", "destroy");

    private final Javac javac;
    private final CrossingValues crossing;
    private final Diagnostics diagnostics;

    public JsModuleChecks(Javac javac, Diagnostics diagnostics) {
        this.javac = javac;
        this.crossing = new CrossingValues(javac);
        this.diagnostics = diagnostics;
    }

    public void report(TypeElement type) {
        var module = type.getAnnotation(JsModule.class);
        if (module != null && !isPath(module.value())) {
            diagnostics.error(javac.pathOf(type), ErrorCode.JS_MODULE_PATH, module.value());
        }

        for (var method : ElementFilter.methodsIn(type.getEnclosedElements())) {
            var function = method.getAnnotation(JsFunction.class);
            if (function == null) continue;

            if (module == null) {
                diagnostics.error(javac.pathOf(method), ErrorCode.JS_FUNCTION_WITHOUT_MODULE,
                        method.getSimpleName().toString(), type.getQualifiedName().toString());
            }
            reportFunction(method, function);
        }

        if (javac.isWidget(type.asType())) {
            reportWidget(type);
        }
    }

    static String exportOf(ExecutableElement method) {
        var name = method.getAnnotation(JsFunction.class).name();

        return name.isEmpty() ? method.getSimpleName().toString() : name;
    }

    static boolean isPath(String module) {
        return PATH.matcher(module).matches();
    }

    static boolean isWidgetMethod(ExecutableElement method) {
        return !RESERVED.contains(method.getSimpleName().toString()) && !method.isDefault() && !method.isVarArgs();
    }

    private void reportFunction(ExecutableElement method, JsFunction function) {
        var at = javac.pathOf(method);
        var name = method.getSimpleName().toString();
        var export = exportOf(method);
        if (!EXPORT.matcher(export).matches()) {
            diagnostics.error(at, ErrorCode.JS_FUNCTION_NAME, name, export);
        }
        if (!method.getModifiers().contains(Modifier.STATIC)) {
            diagnostics.error(at, ErrorCode.JS_FUNCTION_NOT_STATIC, name);
            return;
        }

        var isClient = method.getModifiers().contains(Modifier.NATIVE);
        if (isClient == (function.server() == Side.JAVA)) {
            diagnostics.error(at, ErrorCode.JS_FUNCTION_SIDE, name);
            return;
        }

        if (!isClient && !Javac.isPublic(method)) {
            diagnostics.error(at, ErrorCode.JS_FUNCTION_NOT_PUBLIC, name, method.getEnclosingElement().toString());
        }

        for (var parameter : method.getParameters()) {
            if (!isParameter(parameter.asType(), isClient)) {
                diagnostics.error(javac.pathOf(parameter), ErrorCode.JS_FUNCTION_PARAMETER,
                        parameter.getSimpleName().toString(), name, javac.printedName(parameter.asType()));
            }
        }
        var isWidget = isClient && javac.isWidget(method.getReturnType());
        if (isWidget && !takesAnElement(method)) {
            diagnostics.error(at, ErrorCode.JS_WIDGET_PARAMETER, name);
        }
        if (!isWidget && !isResult(method.getReturnType())) {
            diagnostics.error(at, ErrorCode.JS_FUNCTION_RESULT, name, javac.printedName(method.getReturnType()));
        }
    }

    private void reportWidget(TypeElement type) {
        var methods = javac.objectMethodsOf(type);
        for (var method : methods) {
            reportWidgetMethod(type, method);
        }

        methods.stream()
                .filter(it -> methods.stream().anyMatch(other -> javac.isOverload(type, it, other)))
                .map(it -> it.getSimpleName().toString())
                .distinct()
                .forEach(it -> diagnostics.error(javac.pathOf(type), ErrorCode.JS_WIDGET_METHOD_OVERLOADED, type.getSimpleName().toString(), it));
    }

    private void reportWidgetMethod(TypeElement type, ExecutableElement method) {
        var at = javac.pathOf(method.getEnclosingElement().equals(type) ? method : type);
        var name = method.getSimpleName().toString();
        var widget = type.getSimpleName().toString();
        if (RESERVED.contains(name)) {
            diagnostics.error(at, ErrorCode.JS_WIDGET_METHOD_RESERVED, name, widget);
            return;
        }
        if (method.isDefault()) {
            diagnostics.error(at, ErrorCode.JS_WIDGET_METHOD_DEFAULT, name, widget);
            return;
        }

        var signature = (ExecutableType) javac.memberTypeOf(type.asType(), method);
        for (int i = 0; i < method.getParameters().size(); i++) {
            var parameter = signature.getParameterTypes().get(i);
            if (!crossing.contains(parameter) && !isCallback(parameter)) {
                diagnostics.error(at, ErrorCode.JS_WIDGET_METHOD_PARAMETER,
                        method.getParameters().get(i).getSimpleName().toString(), name, widget, javac.printedName(parameter));
            }
        }
        if (!isResult(signature.getReturnType())) {
            diagnostics.error(at, ErrorCode.JS_WIDGET_METHOD_RESULT, name, widget, javac.printedName(signature.getReturnType()));
        }
    }

    private boolean isParameter(TypeMirror type, boolean isClient) {
        return crossing.contains(type) || isClient && (javac.isDomElement(type) || isCallback(type));
    }

    private boolean takesAnElement(ExecutableElement method) {
        if (method.getParameters().isEmpty()) return false;

        var first = method.getParameters().getFirst().asType();

        return first.getKind() == TypeKind.ERROR || javac.isDomElement(first);
    }

    private boolean isResult(TypeMirror type) {
        return type.getKind() == TypeKind.VOID || crossing.contains(type);
    }

    private boolean isCallback(TypeMirror type) {
        return !HandlerLowering.isServerHandler(javac, type) && javac.typeOf(type)
                .flatMap(javac::singleAbstractMethod)
                .map(it -> javac.memberTypeOf(type, it))
                .filter(it -> it instanceof ExecutableType method
                              && method.getParameterTypes().stream().allMatch(crossing::contains)
                              && isResult(method.getReturnType()))
                .isPresent();
    }
}
