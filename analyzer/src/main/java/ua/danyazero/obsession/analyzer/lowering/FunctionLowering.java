package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Place;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.FunctionCall;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import java.util.ArrayList;
import java.util.Optional;

class FunctionLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final HelperLowering helpers;
    private final Diagnostics diagnostics;

    FunctionLowering(Javac javac, ValueLowering values, HelperLowering helpers, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.helpers = helpers;
        this.diagnostics = diagnostics;
    }

    boolean isFunction(ExecutableElement method) {
        return method.getModifiers().contains(Modifier.STATIC)
               && javac.pathOf(method) != null
               && javac.pathOf(method).getLeaf() instanceof MethodTree declaration
               && declaration.getBody() != null;
    }

    boolean isOfLibrary(ExecutableElement method) {
        return method.getModifiers().contains(Modifier.STATIC)
               && javac.pathOf(method.getEnclosingElement()) == null
               && !ownerOf(method).startsWith("java.")
               && !ownerOf(method).startsWith("ua.danyazero.obsession.api.");
    }

    Expression lower(MethodInvocationTree call, Scope scope) {
        var method = javac.methodOf(scope);
        var name = method.getSimpleName().toString();
        if (MethodCycle.has(javac, method)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_HELPER_RECURSION, name);
        }

        var problem = problemOf(method, scope);
        if (problem.isPresent()) {
            return diagnostics.error(scope.path(), problem.get(), name, javac.printedName(javac.typeOf(scope)));
        }

        var arguments = new ArrayList<Expression>();
        for (int i = 0; i < call.getArguments().size(); i++) {
            var value = values.lowerAssigned(call.getArguments().get(i), method.getParameters().get(i).asType(), scope);
            if (value.isError()) return Expression.ERROR;

            arguments.add(value);
        }

        return helpers.bodyOf(method, scope.insideFunction())
                .<Expression>map(it -> new FunctionCall(ownerOf(method), name, true, it, arguments, javac.positionOf(scope.path())))
                .orElse(Expression.ERROR);
    }

    private Optional<ErrorCode> problemOf(ExecutableElement method, Scope scope) {
        if (isCalledByTheRenderer(scope) && !Javac.isPublic(method)) return Optional.of(ErrorCode.VALUE_FUNCTION_NOT_PUBLIC);
        if (method.isVarArgs()) return Optional.of(ErrorCode.VALUE_METHOD_VARARGS);

        return javac.isLocalValue(javac.typeOf(scope)) ? Optional.empty() : Optional.of(ErrorCode.VALUE_METHOD_RESULT);
    }

    private static boolean isCalledByTheRenderer(Scope scope) {
        return scope.place() == Place.VALUE || scope.place() == Place.VIEW;
    }

    private static String ownerOf(ExecutableElement method) {
        return ((TypeElement) method.getEnclosingElement()).getQualifiedName().toString();
    }
}
