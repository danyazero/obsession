package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.VariableTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.LocalBinding;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import java.util.ArrayList;
import java.util.List;

class LocalLowering {

    private final Javac javac;
    private final ValueLowering values;
    private final Diagnostics diagnostics;

    LocalLowering(Javac javac, ValueLowering values, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
    }

    List<LocalBinding> lower(TypeElement component, List<VariableTree> declarations, Scope scope) {
        var bindings = new ArrayList<LocalBinding>();
        for (var declaration : declarations) {
            var at = scope.at(declaration);
            var name = declaration.getName().toString();
            if (!(javac.elementOf(at) instanceof VariableElement local)) {
                throw new IllegalStateException("The declaration of '" + name + "' did not resolve to a variable at " + javac.positionOf(at.path()));
            }
            if (Javac.hasField(component, name)) {
                diagnostics.error(at.path(), ErrorCode.VIEW_LOCAL_FIELD_NAME, name);
            }
            if (javac.isQuery(local.asType())) {
                scope.owner().declareConstant(local, diagnostics.error(at.path(), ErrorCode.QUERY_AS_VALUE, name));
                continue;
            }
            if (!isValueType(local.asType())) {
                var error = diagnostics.error(at.path(), ErrorCode.VIEW_LOCAL_TYPE, name, javac.printedName(local.asType()));
                scope.owner().declareConstant(local, error);
                continue;
            }

            var value = valueOf(declaration, local, at);
            if (value.isError()) {
                scope.owner().declareConstant(local, value);
                continue;
            }
            if (javac.isReactiveList(local.asType()) && !ListLowering.hasOwner(value)) {
                var error = diagnostics.error(at.path(), ErrorCode.VALUE_LIST_WITHOUT_OWNER, declaration.getInitializer());
                scope.owner().declareConstant(local, error);
                continue;
            }
            var type = javac.typeRefOf(local.asType());
            var valueType = javac.typeRefOf(javac.typeOf(at.at(declaration.getInitializer())));
            if (!value.isReactive() && !valueType.isConvertedTo(type)) {
                scope.owner().declareConstant(local, value.parenthesized());
                continue;
            }
            scope.owner().declareDerived(local);
            bindings.add(new LocalBinding(name, type, valueType, value, javac.positionOf(at.path())));
        }

        return bindings;
    }

    private Expression valueOf(VariableTree declaration, VariableElement local, Scope at) {
        var initializer = declaration.getInitializer();
        if (initializer == null) {
            return diagnostics.error(at.path(), ErrorCode.VIEW_LOCAL_NO_INITIALIZER, declaration.getName().toString());
        }

        return values.lowerAssigned(initializer, local.asType(), at);
    }

    private boolean isValueType(TypeMirror type) {
        return javac.isPrimitiveOrString(type)
               || javac.isReactiveList(type)
               || javac.typeOf(type)
                       .map(it -> it.getKind() == ElementKind.ENUM || it.getKind() == ElementKind.RECORD)
                       .orElse(false);
    }
}
