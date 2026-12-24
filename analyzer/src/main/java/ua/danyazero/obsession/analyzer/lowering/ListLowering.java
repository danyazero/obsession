package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.list.ListChanges;
import ua.danyazero.obsession.api.list.ListReads;
import ua.danyazero.obsession.api.list.ListStep;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import javax.lang.model.element.Name;

import java.util.List;
import java.util.Optional;

public class ListLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final RecordAccessors accessors;
    private final NullChecks nulls;
    private final Diagnostics diagnostics;

    ListLowering(Javac javac, ValueLowering values, NullChecks nulls, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.nulls = nulls;
        this.diagnostics = diagnostics;
        this.accessors = new RecordAccessors(javac);
    }

    static boolean hasOwner(Expression list) {
        return switch (list.unchecked()) {
            case VariableExpression variable -> switch (variable.kind()) {
                case STATE, PROP, REACTIVE_PROP, BOUND, DERIVED -> true;
                case FIELD, LOCAL, LOOP_ITEM, EVENT -> false;
            };
            case LiteralExpression literal -> LiteralExpression.isNull(literal);
            case ListQuery query -> hasOwner(query.root());
            case ParenthesisExpression parenthesis -> hasOwner(parenthesis.expression());
            case ConditionExpression condition -> hasOwner(condition.left()) && hasOwner(condition.right());
            case MemberExpression member -> isFieldOfOwner(member);
            default -> false;
        };
    }

    Expression step(MethodInvocationTree invocation, MemberSelectTree select, ListStep step, Scope scope) {
        var source = values.lowerChecked(select.getExpression(), scope);
        if (source.isError()) return Expression.ERROR;

        var arguments = invocation.getArguments();
        var stage = switch (step.value()) {
            case WHERE -> where(arguments.getFirst(), scope);
            case SORTED_BY -> sortedBy(arguments.getFirst(), scope);
            case REVERSED -> Optional.of(ListStage.REVERSED);
        };

        return stage
                .<Expression>map(it -> new ListQuery(source, List.of(it), javac.positionOf(scope.path())))
                .orElse(Expression.ERROR);
    }

    Expression read(MethodInvocationTree invocation, MemberSelectTree select, ListReads reads, Scope scope) {
        var source = values.lowerChecked(select.getExpression(), scope);
        if (source.isError()) return Expression.ERROR;

        var position = javac.positionOf(scope.path());

        return switch (reads.value()) {
            case SIZE -> new ListSize(source, position);
            case EMPTY -> isEmpty(source, position);
            case COUNT -> where(invocation.getArguments().getFirst(), scope)
                    .<Expression>map(it -> new ListSize(new ListQuery(source, List.of(it), position), position))
                    .orElse(Expression.ERROR);
            case SUM_OF_INT -> sum(invocation, source, NumericType.INT, scope);
            case SUM_OF_DOUBLE -> sum(invocation, source, NumericType.DOUBLE, scope);
        };
    }

    private Expression sum(MethodInvocationTree invocation, Expression source, NumericType type, Scope scope) {
        return itemFunction(invocation.getArguments().getFirst(), ErrorCode.VALUE_LIST_SUM_UNSUPPORTED, scope)
                .<Expression>map(it -> new ListSum(source, it.item(), it.body(), type, javac.positionOf(scope.path())))
                .orElse(Expression.ERROR);
    }

    Expression change(MethodInvocationTree invocation, MemberSelectTree select, ListChanges changes, Scope scope) {
        var list = changed(select.getExpression(), select.getIdentifier(), scope);
        if (list.isError()) return Expression.ERROR;

        var position = javac.positionOf(scope.path());

        return switch (changes.value()) {
            case ADD -> {
                var value = values.lower(invocation.getArguments().getFirst(), scope);
                yield value.isError() ? Expression.ERROR : new ListAdd(list, value, ListEnd.LAST, position);
            }
            case CLEAR -> new ListClear(list, position);
            case REMOVE_IF -> where(invocation.getArguments().getFirst(), scope)
                    .<Expression>map(it -> new ListRemoveIf(list, it, position))
                    .orElse(Expression.ERROR);
        };
    }

    Optional<Expression> change(MemberReferenceTree reference, ListChanges changes, List<VariableExpression> arguments, Scope scope) {
        if (changes.value() == ListChanges.Kind.REMOVE_IF) return Optional.empty();

        var list = changed(reference.getQualifierExpression(), reference.getName(), scope);
        if (list.isError()) return Optional.of(Expression.ERROR);

        var position = javac.positionOf(scope.path());

        return Optional.of(changes.value() == ListChanges.Kind.ADD
                ? new ListAdd(list, arguments.getFirst(), ListEnd.LAST, position)
                : new ListClear(list, position));
    }

    private Expression changed(ExpressionTree source, Name name, Scope scope) {
        if (!scope.owner().isReactive()) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_LIST_ACTION_STATIC, name, scope.owner().getQualifiedName());
        }

        if (!scope.inHandler()) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_LIST_ACTION_OUTSIDE_HANDLER, name);
        }

        var list = values.lower(source, scope);
        if (list.isError()) return Expression.ERROR;
        if (!(list instanceof VariableExpression variable)) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_LIST_ACTION_SOURCE_UNSUPPORTED, source);
        }
        if (variable.kind() != VariableKind.STATE) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_LIST_ACTION_NOT_STATE, source, name);
        }

        return list;
    }

    private Optional<ListStage.Where> where(ExpressionTree tree, Scope scope) {
        return itemFunction(tree, ErrorCode.VALUE_LIST_PREDICATE_UNSUPPORTED, scope)
                .map(it -> new ListStage.Where(it.item(), it.body()));
    }

    private Optional<ItemFunction> itemFunction(ExpressionTree tree, ErrorCode unsupported, Scope scope) {
        if (tree instanceof MemberReferenceTree reference) return field(reference, unsupported, scope);
        if (
                !(tree instanceof LambdaExpressionTree lambda)
                || lambda.getParameters().size() != 1
                || lambda.getBodyKind() != LambdaExpressionTree.BodyKind.EXPRESSION
        ) {
            diagnostics.error(scope.advance(tree), unsupported, tree);
            return Optional.empty();
        }

        var lambdaScope = scope.at(lambda);
        var body = values.lowerUnboxed(lambda.getBody(), lambdaScope);
        if (
                body.isError()
                || !(values.lower(lambda.getParameters().getFirst(), lambdaScope) instanceof VariableExpression item)
        ) {
            return Optional.empty();
        }

        return Optional.of(new ItemFunction(item, body));
    }

    private Optional<ItemFunction> field(MemberReferenceTree reference, ErrorCode unsupported, Scope scope) {
        var at = scope.at(reference);
        var accessor = accessors.accessorOf(reference, at);
        if (accessor.isEmpty()) {
            diagnostics.error(at.path(), unsupported, reference);
            return Optional.empty();
        }

        var position = javac.positionOf(at.path());
        var item = new VariableExpression(scope.owner().nextSyntheticName(), VariableKind.LOCAL, position);
        var field = new MemberExpression(accessor.get().getSimpleName().toString(), item, position);

        return Optional.of(new ItemFunction(item, nulls.unboxed(field, accessor.get().getReturnType())));
    }

    private Optional<ListStage> sortedBy(ExpressionTree tree, Scope scope) {
        var treeScope = scope.at(tree);
        var accessor = accessors.accessorOf(tree, treeScope);
        if (accessor.isEmpty()) {
            diagnostics.error(treeScope.path(), ErrorCode.VALUE_LIST_SORT_UNSUPPORTED, tree);
            return Optional.empty();
        }
        var field = accessor.get().getSimpleName().toString();
        var type = accessor.get().getReturnType();
        if (!javac.isSortable(type)) {
            diagnostics.error(treeScope.path(), ErrorCode.VALUE_LIST_SORT_TYPE, field, type);
            return Optional.empty();
        }

        return Optional.of(new ListStage.SortedBy(field));
    }

    private static Expression isEmpty(Expression source, Position position) {
        return new BinaryExpression(
                new ListSize(source, position), BinaryOperator.EQUAL,
                new LiteralExpression(0, LiteralKind.INT, position),
                position
        );
    }


    private static boolean isFieldOfOwner(MemberExpression member) {
        Expression of = member;
        while (of instanceof MemberExpression inner) {
            of = inner.of().unchecked();
        }

        return of instanceof RefRead read && read.facet() == RefFacet.VALUE
               || of instanceof VariableExpression variable && variable.kind() == VariableKind.STATE;
    }

    private record ItemFunction(VariableExpression item, Expression body) { }
}
