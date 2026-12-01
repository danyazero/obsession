package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.DeclaredType;
import java.util.Optional;

public class EachLowering {

    private final Javac javac;
    private final ViewLowering views;
    private final ValueLowering values;
    private final RecordAccessors accessors;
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
        this.accessors = new RecordAccessors(javac);
    }

    Expression each(MethodInvocationTree tree, Scope scope) {
        if (!(tree.getMethodSelect() instanceof MemberSelectTree select) || tree.getArguments().size() != 2) {
            return unsupported(scope, "each");
        }

        var keyTree = tree.getArguments().get(0);
        var factoryTree = tree.getArguments().get(1);
        if (!isRowFactory(factoryTree)) {
            return diagnostics.error(scope.advance(factoryTree), ErrorCode.VIEW_EACH_FACTORY_UNSUPPORTED);
        }

        var key = keyField(keyTree, scope.at(keyTree));
        if (key.isEmpty()) return Expression.ERROR;

        var source = values.lower(select.getExpression(), scope);
        if (source.isError()) return Expression.ERROR;

        var factoryScope = scope.at(factoryTree);
        var item = item(factoryTree, factoryScope);
        var row = row(factoryTree, item, factoryScope);
        if (row.isError()) return Expression.ERROR;

        return new EachNode(source, item, itemType(scope), row, key.get(), null, javac.positionOf(scope.path()));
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

    private VariableExpression item(ExpressionTree factory, Scope factoryScope) {
        if (!(factory instanceof LambdaExpressionTree lambda)) {
            return new VariableExpression("it", VariableKind.LOOP_ITEM, javac.positionOf(factoryScope.path()));
        }
        var parameter = lambda.getParameters().getFirst();

        return new VariableExpression(
                parameter.getName().toString(), VariableKind.LOOP_ITEM,
                javac.positionOf(factoryScope.advance(parameter))
        );
    }

    private String itemType(Scope scope) {
        var type = javac.typeOf(scope);
        if (!(type instanceof DeclaredType declared)) {
            throw new IllegalArgumentException(
                    "Cannot get the item type of each(): expected a declared type, but found " + type
            );
        }
        if (declared.getTypeArguments().isEmpty()) {
            return Object.class.getName();
        }

        return javac.printedName(declared.getTypeArguments().getFirst());
    }

    private Expression row(ExpressionTree factory, VariableExpression item, Scope scope) {
        if (factory instanceof MemberReferenceTree reference) return views.lowerRow(reference, item, scope);
        if (!(factory instanceof LambdaExpressionTree lambda)) {
            return diagnostics.error(scope.path(), ErrorCode.VIEW_EACH_FACTORY_UNSUPPORTED);
        }

        var body = lambda.getBody();
        var view = views.lower(body, scope.insideList());
        if (view.isError() || view instanceof ElementNode || view instanceof ComponentReference) return view;

        return diagnostics.error(scope.advance(body), ErrorCode.VIEW_EACH_ROOT_UNSUPPORTED, view.getClass().getSimpleName());
    }

    private Optional<String> keyField(ExpressionTree key, Scope keyScope) {
        var field = accessors.fieldOf(key, keyScope);
        if (field.isEmpty()) diagnostics.error(keyScope.path(), ErrorCode.VIEW_EACH_KEY_UNSUPPORTED);

        return field;
    }

    private boolean isRowFactory(ExpressionTree factory) {
        return factory instanceof MemberReferenceTree
               || factory instanceof LambdaExpressionTree lambda
                  && lambda.getParameters().size() == 1
                  && lambda.getBodyKind() == LambdaExpressionTree.BodyKind.EXPRESSION;
    }

    private Expression unsupported(Scope scope, String call) {
        return diagnostics.error(scope.path(), ErrorCode.VIEW_EACH_UNSUPPORTED, call);
    }
}
