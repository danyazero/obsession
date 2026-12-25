package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.CallbackCall;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

class HelperLowering {

    private final Javac javac;
    private final NameChecks names;
    private final ValueLowering values;
    private final StatementLowering statements;
    private final Diagnostics diagnostics;
    private final Deque<ExecutableElement> inside = new ArrayDeque<>();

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
        if (!scope.inHandler()) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_HELPER_CALL_OUTSIDE_HANDLER, name);
        }
        if (inside.contains(method)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_HELPER_RECURSION, name);
        }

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

        var helper = lowerHelper(method, scope, dependencies);
        if (helper.isError()) return Expression.ERROR;

        return new CallbackCall(helper, arguments, javac.positionOf(scope.path()));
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

    private Expression lowerHelper(ExecutableElement method, Scope scope, Set<VariableElement> dependencies) {
        var declaration = javac.declarationOf(method);
        if (names.reportUnresolved(declaration)) return Expression.ERROR;

        var at = scope.at(declaration).insideHandler(dependencies);
        if (!(declaration.getLeaf() instanceof MethodTree tree)) return Expression.ERROR;

        var parameters = new ArrayList<VariableExpression>();
        for (var parameter : tree.getParameters()) {
            if (at.isDependency(javac.elementOf(at.at(parameter)))) continue;
            if (!(values.lower(parameter, at) instanceof VariableExpression variable)) return Expression.ERROR;

            parameters.add(variable);
        }

        inside.push(method);
        var body = statements.lower(javac.bodyOf(declaration), at);
        inside.pop();
        if (body.isError()) return Expression.ERROR;

        return new HandlerExpression(null, parameters, body, javac.positionOf(declaration));
    }

    private boolean isDependency(ExpressionTree argument, Scope scope) {
        return argument instanceof IdentifierTree && scope.isDependency(javac.elementOf(scope.advance(argument)));
    }

    private static boolean isVarArgs(ExecutableElement method, int argument) {
        return method.isVarArgs() && argument >= method.getParameters().size() - 1;
    }
}
