package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.list.RefActions;
import ua.danyazero.obsession.api.list.RefReads;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefActionKind;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.RefAction;
import ua.danyazero.obsession.blueprint.expression.RefRead;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;
import java.util.List;

public class RefLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final RecordAccessors accessors;
    private final VariableLowering variables;
    private final Diagnostics diagnostics;

    public RefLowering(Javac javac, ValueLowering values, VariableLowering variables, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.variables = variables;
        this.diagnostics = diagnostics;
        this.accessors = new RecordAccessors(javac);
    }

    public boolean isRef(Scope scope) {
        return javac.elementOf(scope) instanceof VariableElement variable
               && javac.isRef(variable.asType());
    }

    Expression invocation(MethodInvocationTree invocation, MemberSelectTree select, ExecutableElement method, Scope scope) {
        var reads = method.getAnnotation(RefReads.class);
        if (reads != null) return read(select, reads.value(), scope);

        var action = method.getAnnotation(RefActions.class);
        if (action != null) return action(invocation, select, action.value(), scope);

        return diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, invocation);
    }

    private Expression action(MethodInvocationTree invocation, MemberSelectTree select, RefActionKind actionKind, Scope scope) {
        var name = select.getIdentifier();
        if (!scope.owner().isReactive()) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_REF_ACTION_STATIC, name);
        }

        if (!scope.inHandler()) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_REF_ACTION_OUTSIDE_HANDLER, name);
        }

        var ref = ref(select.getExpression(), scope);
        if (ref.isError()) return Expression.ERROR;

        var arguments = invocation.getArguments();
        var position = javac.positionOf(scope.path());

        return switch (actionKind) {
            case PATCH -> patch(ref, select, arguments.get(0), arguments.get(1), scope, position);
            case REPLACE -> replace(ref, arguments.getFirst(), scope, position);
            case REMOVE -> RefAction.remove(ref, position);
        };
    }

    private Expression replace(Expression ref, ExpressionTree valueTree, Scope scope, Position position) {
        var value = values.lower(valueTree, scope);
        if (value.isError()) return Expression.ERROR;

        return RefAction.replace(ref, value, position);
    }

    private Expression patch(
            Expression ref, MemberSelectTree select, ExpressionTree fieldTree,
            ExpressionTree valueTree, Scope scope, Position position
    ) {
        var accessor = accessors.accessorOf(fieldTree, scope.at(fieldTree));
        if (accessor.isEmpty()) {
            return diagnostics.error(scope.advance(fieldTree), ErrorCode.VALUE_REF_FIELD_UNSUPPORTED, fieldTree);
        }

        var value = values.lower(valueTree, scope);
        if (value.isError()) return Expression.ERROR;

        var field = accessor.get().getSimpleName().toString();
        var fieldType = javac.fieldTypeOf(accessor.get(), javac.typeOf(scope.at(select.getExpression())));
        var valueType = javac.typeOf(scope.at(valueTree));

        if (valueType != null && !javac.isAssignable(valueType, fieldType)) {
            return diagnostics.error(scope.advance(valueTree), ErrorCode.VALUE_REF_FIELD_TYPE_MISMATCH, field, fieldType, valueType);
        }

        return RefAction.patch(ref, List.of(new FieldValue(field, value)), position);
    }

    Expression read(MemberSelectTree select, RefFacet facet, Scope scope) {
        var ref = ref(select.getExpression(), scope);
        if (ref.isError()) return Expression.ERROR;
        
        return new RefRead(ref, facet, javac.positionOf(scope.path()));
    }
    
    Expression ref(Tree tree, Scope scope) {
        var at = scope.at(tree);
        if (
                isName(tree) 
                && javac.elementOf(at) instanceof VariableElement variable
                && javac.isRef(variable.asType())
        ) {
            return variables.lowerVariable(variable, at);
        }
        
        return diagnostics.error(at.path(), ErrorCode.VALUE_REF_SOURCE_UNSUPPORTED, tree);
    }

    private boolean isName(Tree tree) {
        return tree instanceof IdentifierTree
                || tree instanceof MemberSelectTree member
                && Javac.isThis(member.getExpression());
    }
}