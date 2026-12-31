package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.WidgetRead;

import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.util.ElementFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

class WidgetRefLowering {

    private final Javac javac;
    private final Diagnostics diagnostics;

    WidgetRefLowering(Javac javac, Diagnostics diagnostics) {
        this.javac = javac;
        this.diagnostics = diagnostics;
    }

    List<String> fields(TypeElement type, Owner unit, Expression view) {
        var names = new ArrayList<String>();
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            if (!javac.isWidgetRef(field.asType())) continue;

            var name = field.getSimpleName().toString();
            if (!isDeclaration(field)) {
                diagnostics.error(javac.pathOf(field), ErrorCode.JS_WIDGET_REF_FIELD, name);
            } else if (!view.isError() && !unit.mountsWidget(name)) {
                diagnostics.error(javac.pathOf(field), ErrorCode.JS_WIDGET_REF_NOT_MOUNTED, name);
            }
            names.add(name);
        }

        return names;
    }

    boolean isRef(Scope scope) {
        return javac.variableOf(scope)
                .filter(it -> javac.isWidgetRef(it.asType()))
                .isPresent();
    }

    boolean isRead(Tree tree, Scope scope) {
        return tree instanceof MethodInvocationTree && javac.isWidgetRead(javac.elementOf(scope.at(tree)));
    }

    Expression read(Tree tree, Scope scope) {
        var at = scope.at(tree);
        if (!at.inHandler()) return diagnostics.error(at.path(), ErrorCode.JS_WIDGET_REF_OUTSIDE_HANDLER, tree);
        if (!(tree instanceof MethodInvocationTree call && call.getMethodSelect() instanceof MemberSelectTree select)) {
            return diagnostics.error(at.path(), ErrorCode.JS_WIDGET_REF_READ, tree);
        }

        return nameOf(select.getExpression(), at.at(select))
                .<Expression>map(it -> new WidgetRead(it, javac.positionOf(at.path())))
                .orElse(Expression.ERROR);
    }

    Optional<String> nameOf(Tree ref, Scope scope) {
        var at = scope.at(ref);
        var name = javac.variableOf(at)
                .filter(it -> javac.isWidgetRef(it.asType()) && PlaceLowering.isName(ref) && PlaceLowering.isFieldOfOwner(it, at))
                .map(it -> it.getSimpleName().toString());
        if (name.isEmpty()) {
            diagnostics.error(at.path(), ErrorCode.JS_WIDGET_REF_AS_VALUE, ref);
        }

        return name;
    }

    private boolean isDeclaration(VariableElement field) {
        return field.getModifiers().contains(Modifier.FINAL)
               && !field.getModifiers().contains(Modifier.STATIC)
               && VariableLowering.placeKindOf(field).isEmpty()
               && javac.pathOf(field).getLeaf() instanceof VariableTree declaration
               && declaration.getInitializer() instanceof NewClassTree;
    }
}
