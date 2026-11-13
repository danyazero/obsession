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
import javax.lang.model.element.VariableElement;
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
        var parameterType = javac.typeOf(attribute);
        var accept = parameterType.flatMap(javac::singleAbstractMethod);
        if (accept.isEmpty()) return values.lower(tree, scope);

        var parameters = accept.get().getParameters();
        var isEvent = isEvent(parameters);
            
        if (isServerHandler(parameters, isEvent)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED, tree);
        }

        return switch (tree) {
            case LambdaExpressionTree lambda -> lambda(lambda, scope, isEvent);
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

    private Expression lambda(
        LambdaExpressionTree lambda,
        Scope scope,
        boolean isEvent
    ) {
        var lambdaScope = scope.at(lambda).insideHandler();
        var parameters = new ArrayList<VariableExpression>();
        if (isEvent) {
            if (!(values.lower(lambda.getParameters().getFirst(), lambdaScope) instanceof VariableExpression event)) {
                return Expression.ERROR;
            }
            parameters.add(event);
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

    private boolean isEvent(List<? extends VariableElement> parameters) {
        return !parameters.isEmpty() && javac.isEvent(parameters.getFirst().asType());
    }
    
    private static boolean isServerHandler(
        List<? extends VariableElement> parameters,
        boolean isEvent
    ) {
        return parameters.size() > (isEvent ? 1 : 0);
    }
    
}
