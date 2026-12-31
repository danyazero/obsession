package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.elements.ElementFactory;
import ua.danyazero.obsession.api.elements.HeadElements;
import ua.danyazero.obsession.api.elements.ReactiveElements;
import ua.danyazero.obsession.api.elements.StaticElements;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HeadNode;
import ua.danyazero.obsession.blueprint.expression.SlotExpression;
import ua.danyazero.obsession.blueprint.expression.TextNode;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import java.util.Optional;
import java.util.Set;

public class ViewLowering {

    private static final Set<String> BUILT_IN_ELEMENTS = Set.of(
            StaticElements.class.getName(),
            ReactiveElements.class.getName(),
            HeadElements.class.getName()
    );

    private final Javac javac;
    private final EachLowering lists;
    private final ValueLowering values;
    private final ElementLowering elements;
    private final Constructors constructors;
    private final ComponentRefLowering components;
    private final Diagnostics diagnostics;

    public ViewLowering(
        Javac javac,
        ValueLowering values,
        AttributesLowering attributes,
        HandlerLowering handlers,
        Constructors constructors,
        Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.values = values;
        this.diagnostics = diagnostics;
        this.constructors = constructors;
        this.elements = new ElementLowering(javac, this, attributes, diagnostics);
        this.components = new ComponentRefLowering(javac, this, values, handlers, constructors, diagnostics);
        this.lists = new EachLowering(javac, this, values, diagnostics);
    }

    public Expression lower(Tree tree, Scope scope) {
        return switch (tree) {
            case MethodInvocationTree invocation -> invocation(invocation, scope);
            case ConditionalExpressionTree conditional -> conditional(conditional, scope);
            case NewClassTree ref -> components.lower(ref, scope);
            case IdentifierTree identifier -> identifier(identifier, scope);
            default -> unsupportedView(scope.at(tree));
        };
    }

    Expression lowerRow(MemberReferenceTree factory, Expression item, Scope scope) {
        return components.lowerRow(factory, item, scope);
    }

    private Expression identifier(IdentifierTree identifier, Scope scope) {
        var at = scope.at(identifier);

        if (javac.elementOf(at) instanceof VariableElement local && local.getKind() == ElementKind.LOCAL_VARIABLE) {
            var read = values.lower(identifier, scope);
            return read.isError() ? read : unsupportedView(at);
        }

        return slot(at).orElseGet(() -> unsupportedView(at));
    }

    private Optional<Expression> slot(Scope at) {
        return javac.variableOf(at)
                .filter(it -> isOwnElementField(it, at))
                .map(it -> slot(it.getSimpleName().toString(), at));
    }

    private Expression slot(String name, Scope at) {
        if (at.inList()) {
            return diagnostics.error(at.path(), ErrorCode.VIEW_SLOT_IN_LIST, at.owner().getQualifiedName(), name);
        }
        if (at.owner().showSlot(name) > 1) {
            return diagnostics.error(at.path(), ErrorCode.VIEW_SLOT_REPEATED, at.owner().getQualifiedName(), name);
        }

        return new SlotExpression(name, javac.positionOf(at.path()));
    }

    private boolean isOwnElementField(VariableElement field, Scope scope) {
        return field.getKind() == ElementKind.FIELD
                && !field.getModifiers().contains(Modifier.STATIC)
                && javac.isElement(field.asType())
                && field.getEnclosingElement() instanceof TypeElement owner
                && owner.getQualifiedName().contentEquals(scope.owner().getQualifiedName())
                && constructors.propOf(owner, field.getSimpleName().toString()).isPresent();
    }

    private Expression invocation(MethodInvocationTree invocation, Scope scope) {
        var invocationScope = scope.at(invocation);
        var method = javac.methodOf(invocationScope);
        var factory = method.getAnnotation(ElementFactory.class);

        if (javac.isEach(method)) return lists.each(invocation, invocationScope);
        if (javac.isEmpty(method)) return lists.empty(invocation, invocationScope);
        if (javac.isHeadOf(method)) return head(invocation, invocationScope);

        if (factory != null) {
            if (!isBuiltIn(method)) {
                return diagnostics.error(invocationScope.path(), ErrorCode.VIEW_ELEMENT_FACTORY_UNSUPPORTED,
                        method.getSimpleName().toString(), method.getEnclosingElement().toString());
            }
            return elements.lower(invocation, factory, scope);
        }

        if (javac.isText(javac.typeOf(invocationScope))) {
            return text(invocation, invocationScope);
        }

        return slot(invocationScope).orElseGet(() -> unsupportedView(invocationScope));
    }

    Expression lowerText(ExpressionTree tree, Scope scope) {
        var value = values.lower(tree, scope);

        return value.isError() ? Expression.ERROR : new TextNode(value, javac.positionOf(scope.at(tree).path()));
    }

    private Expression head(MethodInvocationTree invocation, Scope invocationScope) {
        var children = invocation.getArguments().stream()
                .map(it -> lower(it, invocationScope))
                .toList();
        if (children.stream().anyMatch(Expression::isError)) return Expression.ERROR;

        return new HeadNode(children, javac.positionOf(invocationScope.path()));
    }

    private Expression text(MethodInvocationTree invocation, Scope invocationScope) {
        if (invocation.getArguments().size() != 1) return unsupportedView(invocationScope);

        var value = values.lower(invocation.getArguments().getFirst(), invocationScope);

        return value.isError() ? Expression.ERROR : new TextNode(value, javac.positionOf(invocationScope.path()));
    }

    private Expression conditional(ConditionalExpressionTree conditional, Scope scope) {
        var conditionalScope = scope.at(conditional);
        var condition = values.lower(conditional.getCondition(), conditionalScope);
        var whenTrue = branch(conditional.getTrueExpression(), conditionalScope);
        var whenFalse = branch(conditional.getFalseExpression(), conditionalScope);

        if (condition.isError() || whenTrue.isError() || whenFalse.isError()) return Expression.ERROR;

        if (whenTrue instanceof TextNode(Expression text, Position position)
            && whenFalse instanceof TextNode(Expression otherText, Position otherPosition)) {
                var conditionalPosition = javac.positionOf(conditionalScope.path());

                return new TextNode(new ConditionExpression(condition, text, otherText, conditionalPosition), conditionalPosition);
        }

        return new ConditionExpression(condition, whenTrue, whenFalse, javac.positionOf(conditionalScope.path()));
    }

    private Expression branch(ExpressionTree branch, Scope scope) {
        return branch.getKind() == Tree.Kind.NULL_LITERAL
            ? values.lower(branch, scope) : lower(branch, scope);
    }

    private static boolean isBuiltIn(ExecutableElement factory) {
        return factory.getEnclosingElement() instanceof TypeElement owner
               && BUILT_IN_ELEMENTS.contains(owner.getQualifiedName().toString());
    }

    private Expression unsupportedView(Scope viewScope) {
        return diagnostics.error(viewScope.path(), ErrorCode.VIEW_CHILD_UNSUPPORTED, javac.typeOf(viewScope));
    }
}