package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.list.RefReads;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.ItemPlace;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

class PlaceLowering {

    private final Javac javac;
    private final VariableLowering variables;

    PlaceLowering(Javac javac, VariableLowering variables) {
        this.javac = javac;
        this.variables = variables;
    }

    Optional<Expression> lower(ExpressionTree tree, Scope scope) {
        return tree instanceof MethodInvocationTree
                ? itemPlace(tree, scope)
                : field(tree, scope).map(Expression.class::cast);
    }

    private Optional<VariableExpression> field(ExpressionTree tree, Scope scope) {
        var at = scope.at(tree);
        if (!isName(tree)
            || !(javac.elementOf(at) instanceof VariableElement field)
            || !isFieldOfOwner(field, scope)) {

            return Optional.empty();
        }

        return VariableLowering.placeKindOf(field)
                .map(kind -> {
                    if (kind == VariableKind.STATE) at.owner().useField(field.getSimpleName().toString());
                    return new VariableExpression(field.getSimpleName().toString(), kind, javac.positionOf(at.path()));
                });
    }

    private Optional<Expression> itemPlace(ExpressionTree tree, Scope scope) {
        var path = new ArrayDeque<String>();
        var step = tree;
        while (
                step instanceof MethodInvocationTree call
                && call.getArguments().isEmpty()
                && call.getMethodSelect() instanceof MemberSelectTree select
                && javac.elementOf(scope.at(call)) instanceof ExecutableElement method
        ) {
            if (isValueOfRef(method)) {
                return ref(select.getExpression(), scope)
                        .map(ref -> new ItemPlace(ref, List.copyOf(path), javac.positionOf(scope.at(tree).path())));
            }
            if (!javac.isRecordAccessor(method)) return Optional.empty();

            path.addFirst(method.getSimpleName().toString());
            step = select.getExpression();
        }

        return Optional.empty();
    }

    private Optional<Expression> ref(ExpressionTree tree, Scope scope) {
        var at = scope.at(tree);
        if (!isName(tree)
            || !(javac.elementOf(at) instanceof VariableElement variable)
            || !javac.isRef(variable.asType())
            || !(isFieldOfOwner(variable, scope) || javac.isEachItem(variable))) {

            return Optional.empty();
        }

        return Optional.of(variables.lowerVariable(variable, at));
    }

    private static boolean isValueOfRef(ExecutableElement method) {
        return method.getAnnotation(RefReads.class) instanceof RefReads reads && reads.value() == RefFacet.VALUE;
    }

    private static boolean isFieldOfOwner(VariableElement variable, Scope scope) {
        return variable.getKind().isField()
               && !variable.getModifiers().contains(Modifier.STATIC)
               && variable.getEnclosingElement() instanceof TypeElement owner
               && owner.getQualifiedName().contentEquals(scope.owner().getQualifiedName());
    }

    private static boolean isName(ExpressionTree tree) {
        return tree instanceof IdentifierTree
               || tree instanceof MemberSelectTree member && Javac.isThis(member.getExpression());
    }
}
