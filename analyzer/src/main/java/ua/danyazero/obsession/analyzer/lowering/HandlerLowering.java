package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.Load;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

public class HandlerLowering {
    private static final String SERVER_SIDE = "ua.danyazero.obsession.api.action.ServerSide";
    private static final String UNARY_HANDLER = "ua.danyazero.obsession.api.action.UnaryHandler";
    private static final String BROWSER_EVENT_HANDLER = "ua.danyazero.obsession.api.action.BrowserEventHandler";

    private final Javac javac;
    private final ValueLowering values;
    private final VariableLowering variables;
    private final StatementLowering statements;
    private final Diagnostics diagnostics;

    public HandlerLowering(
        Javac javac,
        ValueLowering values,
        VariableLowering variables,
        StatementLowering statements,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.variables = variables;
        this.statements = statements;
        this.diagnostics = diagnostics;
    }

    public Expression lower(
        ExpressionTree tree,
        ExecutableElement attribute,
        Scope scope 
    ) {
        return lower(tree, attribute.getParameters().getFirst().asType(), scope);
    }

    public Expression lower(
        ExpressionTree tree,
        TypeMirror attribute,
        Scope scope
    ) {
        var accept = javac.typeOf(attribute).flatMap(javac::singleAbstractMethod);
        if (accept.isEmpty()) return values.lower(tree, scope);

        if (takesTheEventOfAnotherElement(attribute, tree, scope)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_HANDLER_EVENT_OF_ANOTHER_ELEMENT, tree);
        }
        if (isServerHandler(attribute)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED, tree);
        }

        return switch (tree) {
            case LambdaExpressionTree lambda -> lambda(lambda, scope);
            case MemberReferenceTree ref -> inlineHandler(ref, scope);
            default -> values.lower(tree, scope);
        };
    }

    private Expression inlineHandler(MemberReferenceTree ref, Scope scope) {
        if (!Javac.isThis(ref.getQualifierExpression())) {
            return diagnostics.error(scope.advance(ref), ErrorCode.STMT_HANDLER_REFERENCE_FOREIGN, ref);
        }
        
        var refScope = scope.at(ref);
        var method = javac.methodOf(refScope);
        if (!isBindable(method, refScope)) return Expression.ERROR;
        
        var declaration = javac.declarationOf(method);
        var declarationScope = scope.at(declaration).insideHandler();
        var body = javac.bodyOf(declaration);
        
        return new HandlerExpression(
            parametersOf(declaration, declarationScope),
            statements.lower(body, declarationScope),
            javac.positionOf(declarationScope.path())
        );
    }

    private Expression lambda(LambdaExpressionTree lambda, Scope scope) {
        var lambdaScope = scope.at(lambda).insideHandler();
        var parameters = new ArrayList<VariableExpression>();
        for (var parameter : lambda.getParameters()) {
            if (!(values.lower(parameter, lambdaScope) instanceof VariableExpression variable)) {
                return Expression.ERROR;
            }
            parameters.add(variable);
        }
        var body = statements.lower(lambda.getBody(), lambdaScope);

        return body.isError() ? Expression.ERROR : new HandlerExpression(parameters, body, javac.positionOf(lambdaScope.path()));
    }

    private List<VariableExpression> parametersOf(TreePath declaration, Scope declarationScope) {
        if (declaration.getLeaf() instanceof MethodTree methodTree) {
            return methodTree.getParameters().stream()
                .map((VariableTree it) -> variables.lower(it, declarationScope.at(it)))
                .map(it -> it instanceof VariableExpression variable ? variable : null)
                .filter(it -> it != null)
                .toList();
        }
        return List.of();
    }
    
    private boolean isBindable(ExecutableElement method, Scope scope) {
        if (isInherited(method, scope)) {
            diagnostics.error(
                scope.path(),
                ErrorCode.STMT_HANDLER_METHOD_INHERITED,
                method.getSimpleName(),
                method.getEnclosingElement().getSimpleName()
            );
            return false;
        }

        if (method.getReturnType().getKind() != TypeKind.VOID) {
            diagnostics.error(scope.path(), ErrorCode.STMT_HANDLER_METHOD_NOT_VOID, method.getSimpleName());
            return false;
        }

        if (method.getAnnotation(Load.class) != null) {
            diagnostics.error(scope.path(), ErrorCode.STMT_HANDLER_METHOD_IS_LOADER, method.getSimpleName());
            return false;
        }

        if (isOverloaded(method)) {
            diagnostics.error(scope.path(), ErrorCode.STMT_HANDLER_METHOD_OVERLOADED, method.getSimpleName());
            return false;
        }

        return true;
    }

    private boolean isServerHandler(TypeMirror attribute) {
        return javac.isAssignable(attribute, SERVER_SIDE)
               || javac.isAssignable(attribute, UNARY_HANDLER) && !javac.isAssignable(attribute, BROWSER_EVENT_HANDLER);
    }

    private boolean takesTheEventOfAnotherElement(TypeMirror attribute, ExpressionTree tree, Scope scope) {
        return javac.isAssignable(attribute, UNARY_HANDLER) && !javac.isAssignable(attribute, BROWSER_EVENT_HANDLER)
               && javac.typeOf(scope.at(tree)) instanceof DeclaredType handler
               && handler.getTypeArguments().size() == 1
               && javac.isEvent(handler.getTypeArguments().getFirst());
    }

    private static boolean isInherited(ExecutableElement method, Scope scope) {
        return method.getEnclosingElement() instanceof TypeElement owner 
            && !owner.getQualifiedName()
                .contentEquals(scope.owner().getQualifiedName());
    }

    private static boolean isOverloaded(ExecutableElement method) {
        if (!(method.getEnclosingElement() instanceof TypeElement owner)) return false;

        return ElementFilter.methodsIn(owner.getEnclosedElements()).stream()
                .filter(it -> it.getSimpleName().contentEquals(method.getSimpleName()))
                .count() > 1;
    }

}
