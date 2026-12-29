package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.CrossingValues;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.Bound;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.SharedConstant;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.Optional;

import javax.lang.model.element.*;

public class VariableLowering {
    private final Javac javac;
    private final LiteralLowering literals;
    private final Constructors constructors;
    private final CrossingValues crossing;
    private final Diagnostics diagnostics;

    public VariableLowering(Javac javac, LiteralLowering literals, Constructors constructors, Diagnostics diagnostics) {
        this.javac = javac;
        this.literals = literals;
        this.constructors = constructors;
        this.crossing = new CrossingValues(javac);
        this.diagnostics = diagnostics;
    }

    public Expression lower(Tree tree, Scope scope) {
        return switch (tree) {
            case VariableTree variable -> lowerVariable(variable, scope);
            case IdentifierTree identifier -> lowerVariable(identifier, scope);
            default -> diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, tree);
        };
    }

    public Expression lowerVariable(VariableElement variable, Scope scope) {
        if (scope.isDependency(variable)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED, variable.getSimpleName());
        }
        var local = scope.owner().readOf(variable, javac.positionOf(scope.path()));
        if (local.isPresent()) {
            return local.get();
        }
        if (isEnumConstant(variable)) {
            return enumConstant(variable, scope);
        }
        if (isConstantField(variable)) {
            return literals.lower(variable.getConstantValue(), scope);
        }
        if (isStaticField(variable)) {
            return sharedConstant(variable, scope);
        }

        return read(variable.getSimpleName().toString(), variableKind(variable), scope);
    }

    private Expression sharedConstant(VariableElement field, Scope scope) {
        var owner = javac.typeOf(field.getEnclosingElement().asType()).orElseThrow();
        if (!field.getModifiers().contains(Modifier.FINAL) || !crossing.contains(field.asType())) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT, field.getSimpleName());
        }
        if (!isPublic(field)) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_CONSTANT_NOT_PUBLIC, field.getSimpleName(), owner.getQualifiedName());
        }

        return scope.owner().useConstant(new SharedConstant(
                owner.getQualifiedName().toString(), field.getSimpleName().toString(), javac.positionOf(scope.path())));
    }

    private VariableExpression read(String name, VariableKind kind, Scope scope) {
        switch (kind) {
            case STATE, PROP, REACTIVE_PROP -> scope.owner().useField(name);
            case BOUND, FIELD, DERIVED, LOOP_ITEM, LOCAL, EVENT -> { }
        }

        return new VariableExpression(name, kind, javac.positionOf(scope.path()));
    }

    VariableKind variableKind(VariableElement variable) {
        if (isEventParameter(variable)) return VariableKind.EVENT;
        if (javac.isEachItem(variable)) return VariableKind.LOOP_ITEM;
        if (isLocal(variable)) return VariableKind.LOCAL;
        var place = placeKindOf(variable);
        if (place.isPresent()) return place.get();
        var prop = propOf(variable);
        if (prop.isPresent()) return prop.get();
        if (isPlainField(variable)) return VariableKind.FIELD;

        throw new IllegalStateException("Cannot classify the variable '" + variable.getSimpleName() + "' of kind " + variable.getKind());
    }

    static Optional<VariableKind> placeKindOf(VariableElement variable) {
        if (variable.getKind() != ElementKind.FIELD) return Optional.empty();
        if (variable.getAnnotation(State.class) != null) return Optional.of(VariableKind.STATE);
        if (variable.getAnnotation(Bound.class) != null) return Optional.of(VariableKind.BOUND);

        return Optional.empty();
    }

    public static boolean isInlinedConstant(VariableElement variable) {
        return isEnumConstant(variable) || isConstantField(variable);
    }

    private Expression lowerVariable(VariableTree tree, Scope scope) {
        if (!(javac.elementOf(scope) instanceof VariableElement variable)) {
            throw new IllegalStateException("Cannot resolve the variable read as '" + tree.getName() + "' at " + javac.positionOf(scope.path()).toString());
        }

        var name = tree.getName().toString();
        var kind = variableKind(variable);
        if (kind == VariableKind.LOCAL && scope.inHandler() && Javac.hasField(ownerOf(variable), name)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_LOCAL_FIELD_NAME, name);
        }

        return read(name, kind, scope);
    }

    private Expression lowerVariable(IdentifierTree tree, Scope scope) {
        if (!(javac.elementOf(scope) instanceof VariableElement variable)) {
            throw new IllegalStateException("Identifier '" +tree.getName() + "' did not resolve to a variable at " + javac.positionOf(scope.path()).toString());
        }

        return lowerVariable(variable, scope);
    }

    private static TypeElement ownerOf(VariableElement local) {
        var element = local.getEnclosingElement();
        while (!(element instanceof TypeElement type)) {
            element = element.getEnclosingElement();
        }
        return type;
    }

    private Optional<VariableKind> propOf(VariableElement field) {
        if (!(field.getKind() == ElementKind.FIELD  && field.getEnclosingElement() instanceof TypeElement owner)) {
            return Optional.empty();
        }

        return constructors.propOf(owner, field.getSimpleName().toString())
            .map(it -> it.isCallback() ? VariableKind.PROP : VariableKind.REACTIVE_PROP);
    }

	private EnumConstantExpression enumConstant(VariableElement constant, Scope scope) {
        var type = javac.typeOf(constant.getEnclosingElement().asType()).orElseThrow();

        return new EnumConstantExpression(type.getQualifiedName().toString(),
                constant.getSimpleName().toString(), javac.positionOf(scope.path()));
    }

    private static boolean isPublic(Element element) {
        if (!element.getModifiers().contains(Modifier.PUBLIC)) return false;

        return !(element.getEnclosingElement() instanceof TypeElement owner) || isPublic(owner);
    }

    private boolean isEventParameter(VariableElement variable) {
        return variable.getKind() == ElementKind.PARAMETER && javac.isEvent(variable.asType());
    }

    private static boolean isLocal(VariableElement variable) {
        return variable.getKind() == ElementKind.LOCAL_VARIABLE 
            || variable.getKind() == ElementKind.PARAMETER
            || variable.getKind() == ElementKind.EXCEPTION_PARAMETER;
    }

    private static boolean isEnumConstant(VariableElement variable) {
        return variable.getKind() == ElementKind.ENUM_CONSTANT;
    }

    private static boolean isConstantField(VariableElement variable) {
        return variable.getKind() == ElementKind.FIELD && variable.getConstantValue() != null;
    }

    private static boolean isPlainField(VariableElement variable) {
        return variable.getKind() == ElementKind.FIELD && !variable.getSimpleName().contentEquals("this");
    }

    private static boolean isStaticField(VariableElement variable) {
        return variable.getKind() == ElementKind.FIELD && isStatic(variable);
    }

    private static boolean isStatic(Element element) {
        return element.getModifiers().contains(Modifier.STATIC);
    }

}
