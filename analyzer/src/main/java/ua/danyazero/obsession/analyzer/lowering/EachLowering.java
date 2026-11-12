package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import java.util.Optional;

public class EachLowering {

    private final Javac javac;
    private final ViewLowering views;
    private final ValueLowering values;
    private final Diagnostics diagnostics;

    EachLowering(
            Javac javac,
            ViewLowering views,
            ValueLowering values,
            Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.views = views;
        this.values = values;
        this.diagnostics = diagnostics;
    }

    Expression each(MethodInvocationTree tree, Scope scope) {
        if (!(tree.getMethodSelect() instanceof MemberSelectTree select) || tree.getArguments().size() != 2) {
            return unsupported(scope, "each");
        }

        var keyTree = tree.getArguments().get(0);
        var factoryTree = tree.getArguments().get(1);
        if (!(factoryTree instanceof LambdaExpressionTree factory) || !isRowFactory(factory)) {
            return diagnostics.error(scope.advance(factoryTree), ErrorCode.VIEW_EACH_FACTORY_UNSUPPORTED);
        }

        var key = keyField(keyTree, scope.at(keyTree));
        if (key.isEmpty()) return Expression.ERROR;

        var source = values.lower(select.getExpression(), scope);
        if (source.isError()) return Expression.ERROR;

        var factoryScope = scope.at(factory);
        var row = row(factory.getBody(), factoryScope);
        if (row.isError()) return Expression.ERROR;

        return new EachNode(
                source, item(factory, factoryScope), row,
                key.get(), null, javac.positionOf(scope.path())
        );
    }

    Expression empty(MethodInvocationTree tree, Scope scope) {
        if (
                !(tree.getMethodSelect() instanceof MemberSelectTree select)
                || !(select.getExpression() instanceof MethodInvocationTree eachCall)
                || tree.getArguments().size() != 1
        ) {
            return unsupported(scope, "empty");
        }

        var eachScope = scope.at(eachCall);
        if (!(javac.elementOf(eachScope) instanceof ExecutableElement method) || !javac.isEach(method)) {
            return unsupported(eachScope, "empty");
        }

        if (!(each(eachCall, eachScope) instanceof EachNode list)) return Expression.ERROR;

        var whenEmpty = views.lower(tree.getArguments().getFirst(), scope);
        if (whenEmpty.isError()) return Expression.ERROR;

        return list.withEmpty(whenEmpty);
    }

    private boolean isRowFactory(LambdaExpressionTree factory) {
        return factory.getParameters().size() == 1
                && factory.getBodyKind() == LambdaExpressionTree.BodyKind.EXPRESSION;
    }

    private VariableExpression item(LambdaExpressionTree factory, Scope factoryScope) {
        var parameter = factory.getParameters().getFirst();

        return new VariableExpression(
                parameter.getName().toString(), VariableKind.LOOP_ITEM,
                javac.positionOf(factoryScope.advance(parameter))
        );
    }

    private Expression row(Tree body, Scope scope) {
        var view = views.lower(body, scope.insideList());
        if (view.isError() || view instanceof ElementNode || view instanceof ComponentReference) return view;

        return diagnostics.error(scope.advance(body), ErrorCode.VIEW_EACH_ROOT_UNSUPPORTED, view.getClass().getSimpleName());
    }

    private Optional<String> keyField(ExpressionTree key, Scope keyScope) {
        var accessor = switch (key) {
            case MemberReferenceTree ignored -> javac.elementOf(keyScope);
            case LambdaExpressionTree lambda -> accessorCalledOn(lambda, keyScope);
            default -> null;
        };

        if (accessor instanceof ExecutableElement method && isRecordAccessor(method)) {
            return Optional.of(method.getSimpleName().toString());
        }

        diagnostics.error(keyScope.path(), ErrorCode.VIEW_EACH_KEY_UNSUPPORTED);
        return Optional.empty();
    }

    // t -> t.id()
    private Element accessorCalledOn(LambdaExpressionTree lambda, Scope scope) {
        if (
                lambda.getParameters().size() != 1
                || !(lambda.getBody() instanceof MethodInvocationTree call)
                || !(call.getMethodSelect() instanceof MemberSelectTree select)
                || !(select.getExpression() instanceof IdentifierTree receiver)
                || !receiver.getName().equals(lambda.getParameters().getFirst().getName())
        ) {
            return null;
        }

        return javac.elementOf(scope.at(call));
    }

    private boolean isRecordAccessor(ExecutableElement method) {
        return method.getParameters().isEmpty()
                && !method.getModifiers().contains(Modifier.STATIC)
                && method.getEnclosingElement() instanceof TypeElement owner
                && owner.getKind() == ElementKind.RECORD
                && owner.getRecordComponents().stream()
                       .anyMatch(it -> it.getSimpleName().contentEquals(method.getSimpleName()));
    }

    private Expression unsupported(Scope scope, String call) {
        return diagnostics.error(scope.path(), ErrorCode.VIEW_EACH_UNSUPPORTED, call);
    }
}
