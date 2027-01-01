package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Optional;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Place;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.FunctionBody;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.CallbackCall;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.ComponentMethodCall;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

class HelperLowering {

    private final Javac javac;
    private final NameChecks names;
    private final ValueLowering values;
    private final StatementLowering statements;
    private final Diagnostics diagnostics;

    HelperLowering(Javac javac, ValueLowering values, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
        this.names = new NameChecks(javac, diagnostics);
        this.statements = new StatementLowering(javac, values, diagnostics);
    }

    Expression lower(MethodInvocationTree call, Scope scope) {
        var method = javac.methodOf(scope);
        var name = method.getSimpleName().toString();
        if (LoaderLowering.isLoader(method)) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_LOADER_CALLED, name);
        }
        if (scope.place() == Place.VALUE) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_METHOD_CALL_MISPLACED, name);
        }
        if (MethodCycle.has(javac, method)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_HELPER_RECURSION, name);
        }

        if (!scope.inHandler()) return methodCall(call, method, scope);

        var dependencies = new HashSet<VariableElement>();
        var arguments = new ArrayList<Expression>();
        for (int i = 0; i < call.getArguments().size(); i++) {
            var argument = call.getArguments().get(i);
            if (isDependency(argument, scope) && !isVarArgs(method, i)) {
                dependencies.add(method.getParameters().get(i));
                continue;
            }

            var value = values.lowerAssigned(argument, method.getParameters().get(i).asType(), scope);
            if (value.isError()) return Expression.ERROR;

            arguments.add(value);
        }

        return bodyOf(method, scope.insideHandler(dependencies))
                .map(it -> new HandlerExpression(null, it.parameters(), it.body(), it.position()))
                .<Expression>map(it -> new CallbackCall(it, arguments, javac.positionOf(scope.path())))
                .orElse(Expression.ERROR);
    }

    boolean isHelperCall(MethodInvocationTree call, Scope scope) {
        var bySelf = call.getMethodSelect() instanceof IdentifierTree
                     || call.getMethodSelect() instanceof MemberSelectTree select && Javac.isThis(select.getExpression());

        return bySelf
               && javac.elementOf(scope) instanceof ExecutableElement method
               && !method.getModifiers().contains(Modifier.STATIC)
               && method.getEnclosingElement() instanceof TypeElement owner
               && owner.getQualifiedName().contentEquals(scope.owner().getQualifiedName());
    }

    private Expression methodCall(MethodInvocationTree call, ExecutableElement method, Scope scope) {
        var name = method.getSimpleName().toString();
        var problem = problemOf(method);
        if (problem.isPresent()) return diagnostics.error(scope.path(), problem.get(), name, javac.printedName(method.getReturnType()));

        var arguments = new ArrayList<Expression>();
        for (int i = 0; i < call.getArguments().size(); i++) {
            var value = values.lowerAssigned(call.getArguments().get(i), method.getParameters().get(i).asType(), scope);
            if (value.isError()) return Expression.ERROR;

            arguments.add(value);
        }

        return bodyOf(method, scope.insideMethod())
                .<Expression>map(it -> new ComponentMethodCall(name, it, arguments, javac.positionOf(scope.path())))
                .orElse(Expression.ERROR);
    }

    private Optional<ErrorCode> problemOf(ExecutableElement method) {
        if (javac.isHeadComponent(method.getEnclosingElement().asType())) return Optional.of(ErrorCode.VALUE_METHOD_OF_HEAD_COMPONENT);
        if (method.getModifiers().contains(Modifier.PRIVATE)) return Optional.of(ErrorCode.VALUE_METHOD_PRIVATE);
        if (method.isVarArgs()) return Optional.of(ErrorCode.VALUE_METHOD_VARARGS);
        if (Javac.isOverloaded(method)) return Optional.of(ErrorCode.VALUE_METHOD_OVERLOADED);

        return javac.isLocalValue(method.getReturnType()) ? Optional.empty() : Optional.of(ErrorCode.VALUE_METHOD_RESULT);
    }

    private Optional<FunctionBody> bodyOf(ExecutableElement method, Scope scope) {
        var declaration = javac.declarationOf(method);
        if (names.reportUnresolved(declaration)) return Optional.empty();

        var at = scope.at(declaration);
        if (!(declaration.getLeaf() instanceof MethodTree tree)) return Optional.empty();

        var parameters = new ArrayList<VariableExpression>();
        for (var parameter : tree.getParameters()) {
            if (at.isDependency(javac.elementOf(at.at(parameter)))) continue;
            if (!(values.lower(parameter, at) instanceof VariableExpression variable)) return Optional.empty();

            parameters.add(variable);
        }

        return statements.lower(javac.bodyOf(declaration), at) instanceof BlockExpression body
                ? Optional.of(new FunctionBody(parameters, body, javac.positionOf(declaration)))
                : Optional.empty();
    }

    private boolean isDependency(ExpressionTree argument, Scope scope) {
        return argument instanceof IdentifierTree && scope.isDependency(javac.elementOf(scope.advance(argument)));
    }

    private static boolean isVarArgs(ExecutableElement method, int argument) {
        return method.isVarArgs() && argument >= method.getParameters().size() - 1;
    }
}
