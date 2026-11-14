package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.list.EditStep;
import ua.danyazero.obsession.api.list.RefActions;
import ua.danyazero.obsession.api.list.RefReads;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefActionKind;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.RecordPatch;
import ua.danyazero.obsession.blueprint.expression.RefAction;
import ua.danyazero.obsession.blueprint.expression.RefRead;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

    public boolean isEditStep(ExecutableElement method) {
        return method.getAnnotation(EditStep.class) != null;
    }

    public Expression edit(MethodInvocationTree chain, MemberSelectTree select, Scope scope) {
        var kind = editStepOf(scope);
        if (kind != EditStep.Kind.SAVE && kind != EditStep.Kind.VALUE) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_REF_EDIT_UNSUPPORTED, chain);
        }

        if (kind == EditStep.Kind.SAVE && !canAct(select.getIdentifier(), scope)) return Expression.ERROR;

        var changes = new ArrayList<FieldValue>();
        var ref = edited(select.getExpression(), scope, changes);
        if (ref.isError()) return Expression.ERROR;

        if (changes.isEmpty()) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_REF_EDIT_UNSUPPORTED, chain);
        }

        var position = javac.positionOf(scope.path());

        return kind == EditStep.Kind.SAVE
                ? RefAction.patch(ref, changes, position)
                : new RecordPatch(new RefRead(ref, RefFacet.VALUE, position), changes, position);
    }

    private Expression edited(ExpressionTree edit, Scope scope, List<FieldValue> changes) {
        var at = scope.at(edit);
        if (
                edit instanceof MethodInvocationTree call
                && call.getMethodSelect() instanceof MemberSelectTree select
        ) {
            var kind = editStepOf(at);
            if (kind == EditStep.Kind.START) return ref(select.getExpression(), at);
            if (kind == EditStep.Kind.CHANGE) {
                var ref = edited(select.getExpression(), at, changes);
                if (ref.isError()) return Expression.ERROR;

                var arguments = call.getArguments();
                var change = change(select.getExpression(), arguments.get(0), arguments.get(1), at);
                change.ifPresent(changes::add);

                return change.isPresent() ? ref : Expression.ERROR;
            }
        }

        return diagnostics.error(at.path(), ErrorCode.VALUE_REF_EDIT_UNSUPPORTED, edit);
    }

    private EditStep.Kind editStepOf(Scope scope) {
        return javac.elementOf(scope) instanceof ExecutableElement method
               && method.getAnnotation(EditStep.class) instanceof EditStep step
                ? step.value()
                : null;
    }

    Expression invocation(MethodInvocationTree invocation, MemberSelectTree select, ExecutableElement method, Scope scope) {
        var reads = method.getAnnotation(RefReads.class);
        if (reads != null) return read(select, reads.value(), scope);

        var action = method.getAnnotation(RefActions.class);
        if (action != null) return action(invocation, select, action.value(), scope);

        return diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, invocation);
    }

    private Expression action(MethodInvocationTree invocation, MemberSelectTree select, RefActionKind actionKind, Scope scope) {
        if (!canAct(select.getIdentifier(), scope)) return Expression.ERROR;

        var ref = ref(select.getExpression(), scope);
        if (ref.isError()) return Expression.ERROR;

        var arguments = invocation.getArguments();
        var position = javac.positionOf(scope.path());

        return switch (actionKind) {
            case PATCH -> change(select.getExpression(), arguments.get(0), arguments.get(1), scope)
                    .<Expression>map(it -> RefAction.patch(ref, List.of(it), position))
                    .orElse(Expression.ERROR);
            case REPLACE -> replace(ref, arguments.getFirst(), scope, position);
            case REMOVE -> RefAction.remove(ref, position);
        };
    }

    private Expression replace(Expression ref, ExpressionTree valueTree, Scope scope, Position position) {
        var value = values.lower(valueTree, scope);
        if (value.isError()) return Expression.ERROR;

        return RefAction.replace(ref, value, position);
    }

    private Optional<FieldValue> change(ExpressionTree target, ExpressionTree fieldTree, ExpressionTree valueTree, Scope scope) {
        var accessor = accessors.accessorOf(fieldTree, scope.at(fieldTree));
        if (accessor.isEmpty()) {
            diagnostics.error(scope.advance(fieldTree), ErrorCode.VALUE_REF_FIELD_UNSUPPORTED, fieldTree);
            return Optional.empty();
        }

        var value = values.lower(valueTree, scope);
        if (value.isError()) return Optional.empty();

        var field = accessor.get().getSimpleName().toString();
        var fieldType = javac.fieldTypeOf(accessor.get(), javac.typeOf(scope.at(target)));
        var valueType = javac.typeOf(scope.at(valueTree));

        if (valueType != null && !javac.isAssignable(valueType, fieldType)) {
            diagnostics.error(scope.advance(valueTree), ErrorCode.VALUE_REF_FIELD_TYPE_MISMATCH, field, fieldType, valueType);
            return Optional.empty();
        }

        return Optional.of(new FieldValue(field, value));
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

    private boolean canAct(Object action, Scope scope) {
        if (!scope.owner().isReactive()) {
            diagnostics.error(scope.path(), ErrorCode.VALUE_REF_ACTION_STATIC, action, scope.owner().getQualifiedName());
            return false;
        }

        if (!scope.inHandler()) {
            diagnostics.error(scope.path(), ErrorCode.VALUE_REF_ACTION_OUTSIDE_HANDLER, action);
            return false;
        }

        return true;
    }

    private boolean isName(Tree tree) {
        return tree instanceof IdentifierTree
                || tree instanceof MemberSelectTree member
                && Javac.isThis(member.getExpression());
    }
}
