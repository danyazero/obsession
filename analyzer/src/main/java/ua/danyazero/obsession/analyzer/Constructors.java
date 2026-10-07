package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.api.State;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.util.ElementFilter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class Constructors {

    private final Javac javac;
    private final Map<ExecutableElement, ConstructorBinding> known = new HashMap<>();

    public Constructors(Javac javac) {
        this.javac = javac;
    }

    public List<ConstructorBinding> of(TypeElement owner) {
        return ElementFilter.constructorsIn(owner.getEnclosedElements()).stream()
                .map(this::bindingOf)
                .toList();
    }

    public List<PropField> propsOf(TypeElement owner) {
        var bound = boundFields(of(owner));

        return ElementFilter.fieldsIn(owner.getEnclosedElements()).stream()
                .filter(field -> bound.contains(field.getSimpleName().toString()))
                .map(this::prop)
                .toList();
    }

    private ConstructorBinding bindingOf(ExecutableElement constructor) {
        var cached = known.get(constructor);
        if (cached != null) return cached;

        var binding = new ConstructorBinding(parameterTypesOf(constructor), parametersOf(constructor));
        known.put(constructor, binding);

        return binding;
    }

    private List<ParameterBinding> parametersOf(ExecutableElement constructor) {
        var declaration = javac.declarationOf(constructor);
        var body = javac.bodyOf(declaration);
        var bodyPath = new TreePath(declaration, body);
        var statements = body.getStatements();

        var targets = new LinkedHashMap<String, ParameterBinding>();
        delegationIn(statements, bodyPath)
                .ifPresent(call -> targets.putAll(throughDelegation(call, constructor)));
        targets.putAll(assignedIn(statements, constructor));

        return constructor.getParameters().stream()
                .map(parameter -> targets.getOrDefault(nameOf(parameter), ParameterBinding.SERVER_ONLY))
                .toList();
    }

    private Map<String, ParameterBinding> assignedIn(List<? extends StatementTree> statements,
                                                     ExecutableElement constructor) {
        var targets = new LinkedHashMap<String, ParameterBinding>();
        for (StatementTree statement : statements) {
            assignmentIn(statement).ifPresent(assignment -> bind(assignment, constructor, targets));
        }

        return targets;
    }

    private void bind(AssignmentTree assignment, ExecutableElement constructor,
                      Map<String, ParameterBinding> targets) {
        var field = ownFieldOf(assignment.getVariable(), constructor);
        var parameter = parameterOf(assignment.getExpression(), constructor);
        if (field.isEmpty() || parameter.isEmpty()) return;

        targets.put(nameOf(parameter.get()), targetOf(field.get()));
    }

    private Map<String, ParameterBinding> throughDelegation(TreePath callPath, ExecutableElement constructor) {
        if (!(javac.elementOf(callPath) instanceof ExecutableElement target)) return Map.of();
        if (!(callPath.getLeaf() instanceof MethodInvocationTree call)) return Map.of();
        if (target.isVarArgs()) return Map.of();

        var bindings = bindingOf(target).parameters();
        var arguments = call.getArguments();

        var targets = new LinkedHashMap<String, ParameterBinding>();
        for (int i = 0; i < arguments.size() && i < bindings.size(); i++) {
            var parameter = parameterOf(arguments.get(i), constructor);
            if (parameter.isEmpty()) continue;

            targets.merge(nameOf(parameter.get()), bindings.get(i), Constructors::sameOrNothing);
        }

        return targets;
    }

    private Optional<TreePath> delegationIn(List<? extends StatementTree> statements, TreePath body) {
        for (StatementTree statement : statements) {
            var call = thisCallOf(statement);
            if (call.isPresent()) return Optional.of(new TreePath(new TreePath(body, statement), call.get()));
        }

        return Optional.empty();
    }

    private Optional<VariableElement> ownFieldOf(ExpressionTree target, ExecutableElement constructor) {
        if (!(target instanceof MemberSelectTree member) || !Javac.isThis(member.getExpression()))
            return Optional.empty();

        for (VariableElement field : fieldsOf(constructor)) {
            if (field.getModifiers().contains(Modifier.STATIC)) continue;
            if (field.getSimpleName().contentEquals(member.getIdentifier())) return Optional.of(field);
        }

        return Optional.empty();
    }

    private PropField prop(VariableElement field) {
        return new PropField(nameOf(field), field.asType().toString(), isCallback(field));
    }

    private boolean isCallback(VariableElement field) {
        return javac.typeOf(field.asType())
                .flatMap(javac::singleAbstractMethod)
                .isPresent();
    }

    private List<String> parameterTypesOf(ExecutableElement constructor) {
        return constructor.getParameters().stream()
                .map(parameter -> javac.erasedName(parameter.asType()))
                .toList();
    }

    private static ParameterBinding targetOf(VariableElement field) {
        return field.getAnnotation(State.class) != null
                ? new ParameterBinding.StateSeed(nameOf(field))
                : new ParameterBinding.Prop(nameOf(field));
    }

    private static Optional<VariableElement> parameterOf(ExpressionTree value, ExecutableElement constructor) {
        if (!(value instanceof IdentifierTree identifier)) return Optional.empty();

        for (VariableElement parameter : constructor.getParameters()) {
            if (parameter.getSimpleName().contentEquals(identifier.getName())) return Optional.of(parameter);
        }

        return Optional.empty();
    }

    private static Optional<AssignmentTree> assignmentIn(StatementTree statement) {
        return statement instanceof ExpressionStatementTree expression
               && expression.getExpression() instanceof AssignmentTree assignment
                ? Optional.of(assignment) : Optional.empty();
    }

    private static Optional<MethodInvocationTree> thisCallOf(StatementTree statement) {
        return statement instanceof ExpressionStatementTree expression
               && expression.getExpression() instanceof MethodInvocationTree call
               && Javac.isThis(call.getMethodSelect())
                ? Optional.of(call) : Optional.empty();
    }

    private static ParameterBinding sameOrNothing(ParameterBinding first, ParameterBinding second) {
        return first.equals(second) ? first : ParameterBinding.SERVER_ONLY;
    }

    private static Set<String> boundFields(List<ConstructorBinding> constructors) {
        var fields = new LinkedHashSet<String>();
        for (ConstructorBinding constructor : constructors) {
            for (ParameterBinding binding : constructor.parameters()) {
                if (binding instanceof ParameterBinding.Prop prop) fields.add(prop.field());
            }
        }

        return fields;
    }

    private static List<VariableElement> fieldsOf(ExecutableElement constructor) {
        return constructor.getEnclosingElement() instanceof TypeElement owner
                ? ElementFilter.fieldsIn(owner.getEnclosedElements()) : List.of();
    }

    private static String nameOf(VariableElement variable) {
        return variable.getSimpleName().toString();
    }

}