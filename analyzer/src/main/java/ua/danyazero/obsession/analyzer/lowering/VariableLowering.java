package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import javax.lang.model.element.*;

public class VariableLowering implements Lowering<Tree> {
    private final Javac javac;
    private final Diagnostics diagnostics;
    private final LiteralLowering literals;

    public VariableLowering(Javac javac, LiteralLowering literals, Diagnostics diagnostics) {
        this.javac = javac;
        this.literals = literals;
        this.diagnostics = diagnostics;
    }

    @Override
    public Expression lower(Tree tree, Scope scope) {
        var advancedScope = scope.at(tree);
        return switch (tree) {
            case VariableTree variable -> lowerVariable(variable, advancedScope);
            case IdentifierTree identifier -> lowerVariable(identifier, advancedScope);
            default -> diagnostics.error(advancedScope.path(), ErrorCode.VALUE_UNSUPPORTED, tree);
        };
    }

    private Expression lowerVariable(VariableTree tree, Scope scope) {
        return javac.elementOf(scope) instanceof VariableElement variableElement
                ? new VariableExpression(tree.getName().toString(), variableKind(variableElement))
                : new VariableExpression(tree.getName().toString(), VariableKind.DEFAULT);
    }

    private Expression lowerVariable(IdentifierTree tree, Scope scope) {
        if (!(javac.elementOf(scope) instanceof VariableElement variable))
            return new VariableExpression(tree.getName().toString(), VariableKind.DEFAULT);

        return lowerVariable(variable, scope);
    }

    public Expression lowerVariable(VariableElement variable, Scope scope) {
        if (isEnumConstant(variable)) return enumConstant(variable);
        if (isConstantField(variable)) return literals.lower(variable.getConstantValue(), scope);
        if (isStaticField(variable))
            return diagnostics.error(scope.path(), ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT, variable.getSimpleName());

        var variableKind = variableKind(variable);
        if (isPropRead(variableKind)) scope.read(variable.getSimpleName().toString());

        return new VariableExpression(variable.getSimpleName().toString(), variableKind);
    }

    private VariableKind variableKind(VariableElement variable) {
        if (variable.getKind() == ElementKind.LOCAL_VARIABLE) return VariableKind.LOCAL;
        if (variable.getAnnotation(State.class) != null) return VariableKind.STATE;
        if (isPlainField(variable)) return VariableKind.FIELD;

        return VariableKind.DEFAULT;
    }

    private EnumConstantExpression enumConstant(VariableElement constant) {
        var type = javac.typeOf(constant.getEnclosingElement());

        return new EnumConstantExpression(type.getQualifiedName().toString(),
                constant.getSimpleName().toString());
    }

    public static boolean isInlinedConstant(VariableElement variable) {
        return isEnumConstant(variable) || isConstantField(variable);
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

    private static boolean isPropRead(VariableKind kind) {
        return kind == VariableKind.PROP || kind == VariableKind.REACTIVE_PROP;
    }

    private static boolean isStaticField(VariableElement variable) {
        return variable.getKind() == ElementKind.FIELD && isStatic(variable);
    }

    private static boolean isStatic(Element element) {
        return element.getModifiers().contains(Modifier.STATIC);
    }

}
