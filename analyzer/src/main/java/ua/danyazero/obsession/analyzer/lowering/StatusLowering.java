package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.StatusFacet;
import ua.danyazero.obsession.blueprint.StatusOwner;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

class StatusLowering {
    private static final String HANDLER_STATUS = "ua.danyazero.obsession.api.action.HandlerStatus";

    private final Javac javac;
    private final QueryUseLowering queries;
    private final Diagnostics diagnostics;
    private final Map<TypeElement, Map<String, Boolean>> handlers = new HashMap<>();

    StatusLowering(Javac javac, QueryUseLowering queries, Diagnostics diagnostics) {
        this.javac = javac;
        this.queries = queries;
        this.diagnostics = diagnostics;
    }

    Expression lower(MethodInvocationTree invocation, Scope scope) {
        var function = javac.elementOf(scope).getSimpleName().toString();
        if (scope.inMethod()) return diagnostics.error(scope.path(), ErrorCode.VALUE_METHOD_STATUS, function);

        var arguments = invocation.getArguments();
        var found = ownerOf(arguments.getFirst(), scope);
        if (found.isEmpty()) return Expression.ERROR;

        var owner = found.get();
        var position = javac.positionOf(scope.path());
        return switch (function) {
            case "isPending" -> new StatusRead(owner, StatusFacet.PENDING, position);
            case "errorOf" -> new StatusRead(owner, StatusFacet.ERROR, position);
            case "isFailed" -> new StatusRead(owner, StatusFacet.FAILED, position);
            case "clearError" -> new ClearError(owner, position);
            case "failedWith" -> exceptionOf(arguments.get(1), scope)
                    .<Expression>map(it -> new FailedWith(owner, it, position))
                    .orElse(Expression.ERROR);
            case "detailsOf" -> exceptionOf(arguments.get(1), scope)
                    .<Expression>map(it -> new DetailsOf(owner, it, javac.typeRefOf(javac.typeOf(scope)), position))
                    .orElse(Expression.ERROR);
            default -> throw new IllegalStateException("HandlerStatus has no status function " + function);
        };
    }

    static boolean isStatusFunction(ExecutableElement method) {
        return method.getEnclosingElement() instanceof TypeElement owner
               && owner.getQualifiedName().contentEquals(HANDLER_STATUS);
    }

    static boolean isStatusArgument(Javac javac, TreePath argument) {
        var call = argument.getParentPath();

        return call.getLeaf() instanceof MethodInvocationTree
               && javac.elementOf(call) instanceof ExecutableElement function
               && isStatusFunction(function);
    }

    private Optional<StatusOwner> ownerOf(ExpressionTree argument, Scope scope) {
        var at = scope.at(argument);

        return queries.isQuery(at)
                ? queries.nameOf(at).map(StatusOwner::query)
                : handlerOf(argument, scope).map(StatusOwner::handler);
    }

    private Optional<String> handlerOf(ExpressionTree argument, Scope scope) {
        var at = scope.at(argument);
        if (
                !(argument instanceof MemberReferenceTree reference)
                || !Javac.isThis(reference.getQualifierExpression())
                || !(javac.elementOf(at) instanceof ExecutableElement method)
                || !(method.getEnclosingElement() instanceof TypeElement component)
                || !component.getQualifiedName().contentEquals(scope.owner().getQualifiedName())
        ) {
            diagnostics.error(at.path(), ErrorCode.VALUE_STATUS_NOT_A_METHOD, argument);
            return Optional.empty();
        }

        var name = method.getSimpleName().toString();
        var hasRun = handlers.computeIfAbsent(component, it -> HandlerUses.of(javac, it)).get(name);
        if (hasRun == null) {
            diagnostics.error(at.path(), ErrorCode.VALUE_STATUS_NOT_A_HANDLER, name);
            return Optional.empty();
        }
        if (!hasRun) {
            diagnostics.error(at.path(), ErrorCode.VALUE_STATUS_WITHOUT_RUN, name);
        }

        return Optional.of(name);
    }

    private Optional<String> exceptionOf(ExpressionTree argument, Scope scope) {
        if (!(argument instanceof MemberSelectTree select) || !select.getIdentifier().contentEquals("class")) {
            diagnostics.error(scope.advance(argument), ErrorCode.VALUE_STATUS_TYPE_NOT_LITERAL, argument);
            return Optional.empty();
        }

        return Optional.of(javac.binaryName(javac.typeOf(scope.at(select).at(select.getExpression()))));
    }
}
