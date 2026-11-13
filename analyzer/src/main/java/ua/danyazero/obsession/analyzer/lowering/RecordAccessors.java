package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;

import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import java.util.Optional;

public class RecordAccessors {

    private final Javac javac;

    public RecordAccessors(Javac javac) {
        this.javac = javac;
    }

    Optional<String> fieldOf(ExpressionTree tree, Scope scope) {
        return accessorOf(tree, scope).map(it -> it.getSimpleName().toString());
    }

    Optional<ExecutableElement> accessorOf(ExpressionTree tree, Scope scope) {
        var accessor = switch (tree) {
            case MemberReferenceTree ignored -> javac.elementOf(scope);
            case LambdaExpressionTree lambda -> accessorCalledOn(lambda, scope);
            default -> null;
        };

        return accessor instanceof ExecutableElement method && javac.isRecordAccessor(method)
                ? Optional.of(method)
                : Optional.empty();
    }

    private Element accessorCalledOn(LambdaExpressionTree lambda, Scope scope) {
        if (
                lambda.getParameters().size() != 1
                || !(lambda.getBody() instanceof MethodInvocationTree invocation)
                || !(invocation.getMethodSelect() instanceof MemberSelectTree select)
                || !(select.getExpression() instanceof IdentifierTree receiver)
                || !receiver.getName().equals(lambda.getParameters().getFirst().getName())
        ) {
                    return null;
        }

        return javac.elementOf(scope.at(invocation));
    }
}
