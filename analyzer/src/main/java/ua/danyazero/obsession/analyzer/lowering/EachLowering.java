package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.LocalBinding;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import java.util.List;
import java.util.Optional;

public class EachLowering {

    private static final String REACTIVE_LIST = "ua.danyazero.obsession.api.list.ReactiveList";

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
        var arguments = tree.getArguments();
        if (!(tree.getMethodSelect() instanceof MemberSelectTree select) || arguments.isEmpty() || arguments.size() > 2) {
            return unsupported(scope, "each");
        }

        var factoryTree = arguments.getLast();
        if (!isRowFactory(factoryTree)) {
            return diagnostics.error(scope.advance(factoryTree), ErrorCode.VIEW_EACH_FACTORY_UNSUPPORTED);
        }

        var itemType = itemType(scope);
        var key = eachKeyOf(arguments, itemType, scope);
        if (key.isEmpty()) return Expression.ERROR;

        var source = values.lower(select.getExpression(), scope);
        if (source.isError()) return Expression.ERROR;
        if (!ListLowering.hasOwner(source)) {
            return diagnostics.error(scope.advance(select.getExpression()), ErrorCode.VALUE_LIST_WITHOUT_OWNER, select.getExpression());
        }

        var factoryScope = scope.at(factoryTree);
        var item = item(factoryTree, factoryScope);
        var row = row(factoryTree, item, factoryScope);
        if (row.isError()) return Expression.ERROR;

        var printedType = itemType == null ? Object.class.getName() : javac.printedName(itemType);
        return new EachNode(source, item, printedType, row, key.get(), javac.positionOf(scope.path()));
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

        var position = javac.positionOf(scope.path());
        if (!(list.source() instanceof ListQuery query)) {
            return new ConditionExpression(isEmpty(list.source(), position), whenEmpty, list, position);
        }

        var name = scope.owner().nextSyntheticName();
        var read = new VariableExpression(name, VariableKind.DERIVED, position);
        var shown = new EachNode(read, list.item(), list.itemType(), list.body(), list.key(), list.position());
        var binding = new LocalBinding(name, REACTIVE_LIST + "<" + list.itemType() + ">", query, position);

        return new LetExpression(List.of(binding), new ConditionExpression(isEmpty(read, position), whenEmpty, shown, position), position);
    }

    private static Expression isEmpty(Expression list, Position position) {
        return new BinaryExpression(
                new ListSize(list, position), BinaryOperator.EQUAL,
                new LiteralExpression(0, LiteralKind.INT, position),
                position
        );
    }

    private Optional<ListKey> eachKeyOf(List<? extends ExpressionTree> arguments, TypeMirror itemType, Scope scope) {
        if (arguments.size() == 2) {
            var key = arguments.getFirst();
            var keyScope = scope.at(key);
            var accessor = accessors.accessorOf(key, keyScope);
            if (accessor.isEmpty()) {
                diagnostics.error(keyScope.path(), ErrorCode.VIEW_EACH_KEY_UNSUPPORTED);
                return Optional.empty();
            }

            var keyType = accessor.get().getReturnType();
            if (!javac.isPrimitiveOrString(keyType)) {
                keyTypeError(keyScope.path(), keyType);
                return Optional.empty();
            }

            return Optional.of(new ListKey.Field(accessor.get().getSimpleName().toString()));
        } else if (itemType == null || !javac.isPrimitiveOrString(itemType)) {
            keyTypeError(scope.path(), itemType);
            return Optional.empty();
        }

        return Optional.of(ListKey.ITEM);
    }

    private VariableExpression item(ExpressionTree factory, Scope factoryScope) {
        if (!(factory instanceof LambdaExpressionTree lambda)) {
            var name = factoryScope.owner().nextSyntheticName();
            return new VariableExpression(name, VariableKind.LOOP_ITEM, javac.positionOf(factoryScope.path()));
        }
        var parameter = lambda.getParameters().getFirst();

        return new VariableExpression(
                parameter.getName().toString(), VariableKind.LOOP_ITEM,
                javac.positionOf(factoryScope.advance(parameter))
        );
    }

    private TypeMirror itemType(Scope scope) {
        var type = javac.typeOf(scope);
        if (!(type instanceof DeclaredType declared)) {
            throw new IllegalArgumentException(
                    "Cannot get the item type of each(): expected a declared type, but found " + type
            );
        }

        return declared.getTypeArguments().isEmpty() ? null : declared.getTypeArguments().getFirst();
    }

    private void keyTypeError(TreePath path, TypeMirror type) {
        var printed = type == null ? Object.class.getName() : type.toString();
        diagnostics.error(path, ErrorCode.VIEW_EACH_KEY_TYPE, printed);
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
