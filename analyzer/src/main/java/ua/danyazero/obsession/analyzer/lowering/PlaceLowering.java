package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.Optional;

import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

class PlaceLowering {

    private final Javac javac;

    PlaceLowering(Javac javac) {
        this.javac = javac;
    }

    Optional<VariableExpression> lower(ExpressionTree tree, Scope scope) {
        var at = scope.at(tree);
        if (!isName(tree)
            || !(javac.elementOf(at) instanceof VariableElement field)
            || field.getModifiers().contains(Modifier.STATIC)
            || !(field.getEnclosingElement() instanceof TypeElement owner)
            || !owner.getQualifiedName().contentEquals(scope.owner().getQualifiedName())) {

            return Optional.empty();
        }

        return VariableLowering.placeKindOf(field)
                .map(kind -> new VariableExpression(field.getSimpleName().toString(), kind, javac.positionOf(at.path())));
    }

    private static boolean isName(ExpressionTree tree) {
        return tree instanceof IdentifierTree
               || tree instanceof MemberSelectTree member && Javac.isThis(member.getExpression());
    }
}
