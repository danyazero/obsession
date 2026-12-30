package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.util.TreePath;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.Load;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.ReturnStatement;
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
    private final NameChecks names;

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
        this.names = new NameChecks(javac, diagnostics);
    }

    public Expression lowerEvent(
        ExpressionTree tree,
        TypeMirror attribute,
        Scope scope
    ) {
        return switch (tree) {
            case ParenthesizedTree parenthesized -> lowerEvent(parenthesized.getExpression(), attribute, scope.at(parenthesized));
            case ConditionalExpressionTree conditional -> choice(conditional, attribute, scope.at(conditional));
            default -> lower(tree, attribute, scope);
        };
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
        return switch (tree) {
            case ParenthesizedTree parenthesized -> lower(parenthesized.getExpression(), attribute, scope.at(parenthesized));
            case ConditionalExpressionTree conditional ->
                    diagnostics.error(scope.advance(conditional), ErrorCode.VIEW_CALLBACK_ARGUMENT_CONDITIONAL, conditional);
            case LambdaExpressionTree lambda -> lambda(lambda, attribute, scope);
            case MemberReferenceTree ref -> inlineHandler(ref, attribute, scope);
            default -> values.lower(tree, scope);
        };
    }

    private Expression choice(ConditionalExpressionTree tree, TypeMirror attribute, Scope scope) {
        var condition = values.lowerUnboxed(tree.getCondition(), scope);
        var whenTrue = lowerEvent(tree.getTrueExpression(), attribute, scope);
        var whenFalse = lowerEvent(tree.getFalseExpression(), attribute, scope);
        if (condition.isError() || whenTrue.isError() || whenFalse.isError()) return Expression.ERROR;

        return new ConditionExpression(condition, whenTrue, whenFalse, javac.positionOf(scope.path()));
    }

    private Expression inlineHandler(MemberReferenceTree ref, TypeMirror attribute, Scope scope) {
        if (!Javac.isThis(ref.getQualifierExpression())) {
            var refScope = scope.at(ref).insideHandler(Set.of());

            return referencedCallback(ref, attribute, refScope)
                    .orElseGet(() -> referencedAction(ref, attribute, refScope));
        }
        
        var refScope = scope.at(ref);
        var method = javac.methodOf(refScope);
        if (!isBindable(method, refScope, returnsValue(attribute))) return Expression.ERROR;
        
        var declaration = javac.declarationOf(method);
        if (names.reportUnresolved(declaration)) return Expression.ERROR;

        var declarationScope = scope.at(declaration).insideHandler(dependenciesOf(javac, method.getParameters(), isServerHandler(javac, attribute)));
        var body = statements.lower(javac.bodyOf(declaration), declarationScope);
        if (body.isError()) return Expression.ERROR;

        return new HandlerExpression(
            method.getSimpleName().toString(),
            javac.typeRefOf(javac.typeOf(refScope)),
            parametersOf(declaration, declarationScope),
            RunJoining.join(body),
            javac.positionOf(declarationScope.path())
        );
    }

    private Optional<Expression> referencedCallback(MemberReferenceTree ref, TypeMirror attribute, Scope scope) {
        var callback = javac.typeOf(scope.at(ref.getQualifierExpression()));

        return isServerHandler(javac, callback) == isServerHandler(javac, attribute) && isCalledTheSameWay(callback, attribute)
                ? values.referencedCallback(ref, scope)
                : Optional.empty();
    }

    private List<TypeMirror> signatureOf(TypeMirror of) {
        var method = javac.typeOf(of).flatMap(javac::singleAbstractMethod);
        if (method.isEmpty() || !(javac.memberTypeOf(of, method.get()) instanceof ExecutableType type)) return List.of();

        var signature = new ArrayList<TypeMirror>(type.getParameterTypes());
        if (type.getReturnType().getKind() != TypeKind.VOID) signature.add(type.getReturnType());

        return signature;
    }

    private Expression referencedAction(MemberReferenceTree ref, TypeMirror attribute, Scope scope) {
        var position = javac.positionOf(scope.path());
        var actionMethod = javac.typeOf(attribute)
                .flatMap(javac::singleAbstractMethod)
                .orElseThrow();
        var parameters = actionMethod.getParameters().stream()
                .map(it -> new VariableExpression(scope.owner().nextSyntheticName(), VariableKind.LOCAL, position))
                .toList();
        var action = isServerHandler(javac, attribute) ? Optional.<Expression>empty() : values.referencedAction(ref, parameters, scope);
        if (action.isEmpty()) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_HANDLER_REFERENCE_FOREIGN, ref);
        }

        if (action.get().isError()) return Expression.ERROR;
        var body = returnsValue(attribute) ? new ReturnStatement(action.get(), position) : action.get();

        return new HandlerExpression(null, javac.typeRefOf(javac.expressionTypeOf(scope.path())), parameters, body, position);
    }

    private Expression lambda(LambdaExpressionTree lambda, TypeMirror attribute, Scope scope) {
        var at = scope.at(lambda);
        var elements = lambda.getParameters().stream()
                .map(it -> (VariableElement) javac.elementOf(at.at(it)))
                .toList();
        var lambdaScope = at.insideHandler(dependenciesOf(javac, elements, isServerHandler(javac, attribute)));
        var parameters = new ArrayList<VariableExpression>();
        for (var parameter : lambda.getParameters()) {
            if (lambdaScope.isDependency(javac.elementOf(lambdaScope.at(parameter)))) continue;
            if (!(values.lower(parameter, lambdaScope) instanceof VariableExpression variable)) {
                return Expression.ERROR;
            }
            parameters.add(variable);
        }
        var body = lambda.getBody() instanceof ExpressionTree value && returnsValue(attribute)
                ? returned(value, attribute, lambdaScope)
                : RunJoining.join(statements.lower(lambda.getBody(), lambdaScope));

        return body.isError() ? Expression.ERROR : new HandlerExpression(null, javac.typeRefOf(javac.typeOf(at)), parameters, body, javac.positionOf(lambdaScope.path()));
    }

    private Expression returned(ExpressionTree tree, TypeMirror attribute, Scope scope) {
        var value = values.lowerAssigned(tree, javac.returnTypeOf(attribute), scope);

        return value.isError() ? Expression.ERROR : new ReturnStatement(value, javac.positionOf(scope.advance(tree)));
    }

    private List<VariableExpression> parametersOf(TreePath declaration, Scope scope) {
        if (declaration.getLeaf() instanceof MethodTree methodTree) {
            var parameters = new ArrayList<VariableExpression>();
            for (var parameter : methodTree.getParameters()) {
                var parameterScope = scope.at(parameter);
                if (
                        !scope.isDependency(javac.elementOf(parameterScope))
                        && variables.lower(parameter, parameterScope) instanceof VariableExpression variable
                ) {
                    parameters.add(variable);
                }
            }

            return parameters;
        }
        return List.of();
    }

    static Set<VariableElement> dependenciesOf(Javac javac, List<? extends VariableElement> parameters, boolean isServer) {
        if (!isServer) return Set.of();

        return parameters.stream()
                .filter(it -> !javac.isEvent(it.asType()))
                .collect(Collectors.toUnmodifiableSet());
    }

    private boolean isCalledTheSameWay(TypeMirror callback, TypeMirror attribute) {
        var given = signatureOf(attribute);
        var taken = signatureOf(callback);
        if (given.size() != taken.size()) return false;

        for (int i = 0; i < given.size(); i++) {
            var isConverted = given.get(i).getKind() != taken.get(i).getKind()
                              && (given.get(i).getKind().isPrimitive() || taken.get(i).getKind().isPrimitive());
            if (isConverted) return false;
        }

        return true;
    }

    private boolean isBindable(ExecutableElement method, Scope scope, boolean returnsValue) {
        if (isInherited(method, scope)) {
            diagnostics.error(
                scope.path(),
                ErrorCode.STMT_HANDLER_METHOD_INHERITED,
                method.getSimpleName(),
                method.getEnclosingElement().getSimpleName()
            );
            return false;
        }

        if (!returnsValue && method.getReturnType().getKind() != TypeKind.VOID) {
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

        if (MethodCycle.has(javac, method)) {
            diagnostics.error(scope.path(), ErrorCode.STMT_HELPER_RECURSION, method.getSimpleName());
            return false;
        }

        return true;
    }

    private boolean returnsValue(TypeMirror attribute) {
        return javac.returnTypeOf(attribute).getKind() != TypeKind.VOID;
    }

    static boolean isServerHandler(Javac javac, TypeMirror attribute) {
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
