package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.api.Bound;
import ua.danyazero.obsession.api.State;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;

import java.util.*;
import java.util.stream.Collectors;

public final class Constructors {
    private static final String HANDLER = "ua.danyazero.obsession.api.action.Handler";
    private static final String CSS_VALUE = "ua.danyazero.obsession.api.style.CssValue";

    private final Javac javac;
    private final UnitLookup lookup;
    private final Map<ExecutableElement, ConstructorBinding> known = new HashMap<>();
    private final Map<TypeElement, Map<String, PropField>> propsByOwner = new HashMap<>();

    public Constructors(Javac javac) {
        this(javac, UnitLookup.EMPTY);
    }

    public Constructors(Javac javac, UnitLookup lookup) {
        this.javac = javac;
        this.lookup = lookup;
    }

    public List<ConstructorBinding> of(TypeElement owner) {
        return ElementFilter.constructorsIn(owner.getEnclosedElements()).stream()
                .map(this::bindingOf)
                .flatMap(Optional::stream)
                .toList();
    }
    
    public Optional<PropField> propOf(TypeElement owner, String field) {
        return Optional.ofNullable(propsOf(owner).get(field));
    }

    public Map<String, PropField> propsOf(TypeElement owner) {
        return propsByOwner.computeIfAbsent(owner, this::collectProps);
    }

    public Optional<ConstructorBinding> bindingOf(ExecutableElement constructor) {
        if (constructor.getEnclosingElement() instanceof TypeElement owner && isForeign(owner)) {
            return foreignBindingOf(constructor, owner);
        }

        return Optional.of(sourceBindingOf(constructor));
    }

    public ConstructorBinding sourceBindingOf(ExecutableElement constructor) {
        var cached = known.get(constructor);
        if (cached != null) return cached;

        var binding = new ConstructorBinding(parameterTypesOf(constructor), parametersOf(constructor));
        known.put(constructor, binding);

        return binding;
    }

    public LookupResult lookupOf(TypeElement owner) {
        return lookup.find(owner.getQualifiedName().toString());
    }

    public boolean isCallback(VariableElement field) {
        if (javac.isAssignable(field.asType(), CSS_VALUE)) return false;

        return javac.isAssignable(field.asType(), HANDLER) || isFunctionalInterface(field.asType());
    }

    public boolean setsFromParameter(ExecutableElement constructor, VariableElement field) {
        return sourceBindingOf(constructor).parameters().stream()
                .flatMap(parameter -> parameter.targets().stream())
                .anyMatch(target -> target.field().equals(nameOf(field)));
    }

    private Map<String, PropField> collectProps(TypeElement owner) {
        if (isForeign(owner)) return foreignProps(owner);
        var fromParameters = propFields(of(owner));
        var props = new LinkedHashMap<String, PropField>();

        for (var field : ElementFilter.fieldsIn(owner.getEnclosedElements())) {
            var name = nameOf(field);
            if (fromParameters.contains(name)) props.put(name, prop(field));
        }

        return Collections.unmodifiableMap(props);
    }

    private Optional<ConstructorBinding> foreignBindingOf(ExecutableElement constructor, TypeElement owner) {
        var signature = String.join(",", parameterTypesOf(constructor));
        
        return foreignUnitOf(owner).stream()
                .map(Constructors::constructorsIn)
                .flatMap(Collection::stream)
                .filter(it -> it.signature().equals(signature))
                .findFirst();
    }

    private Map<String, PropField> foreignProps(TypeElement owner) {
        var unit = foreignUnitOf(owner);
        if (unit.isEmpty()) return Map.of();

        var props = new LinkedHashMap<String, PropField>();
        for (var prop : propsIn(unit.get())) {
            props.put(prop.name(), prop);
        }

        return Collections.unmodifiableMap(props);
    }

    private Optional<Unit> foreignUnitOf(TypeElement owner) {
        return lookupOf(owner) instanceof LookupResult.Found(Unit unit) ? Optional.of(unit) : Optional.empty();
    }

    private static List<ConstructorBinding> constructorsIn(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().constructors();
            case HeadUnit head -> head.blueprint().constructors();
        };
    }

    private static List<PropField> propsIn(Unit unit) {
        return switch (unit) {
            case ComponentUnit component -> component.blueprint().props();
            case HeadUnit head -> head.blueprint().props();
        };
    }

    private List<ParameterBinding> parametersOf(ExecutableElement constructor) {
        var declaration = javac.declarationOf(constructor);
        var body = javac.bodyOf(declaration);
        var bodyPath = new TreePath(declaration, body);
        var statements = body.getStatements();

        var slots = new LinkedHashMap<String, ConstructorSlot>();
        delegationIn(statements, bodyPath)
                .ifPresent(call -> slots.putAll(throughDelegation(call, constructor)));
        assignedIn(statements, constructor, slots);
        if (javac.isCanonicalConstructor(constructor)) assignComponents(constructor, slots);

        return bindingsOf(constructor, slots);
    }

    private static void assignComponents(ExecutableElement constructor, Map<String, ConstructorSlot> slots) {
        for (var field : fieldsOf(constructor)) {
            var name = nameOf(field);
            if (constructor.getParameters().stream().anyMatch(it -> nameOf(it).equals(name))) {
                slots.putIfAbsent(name, new ConstructorSlot(name, targetOf(field)));
            }
        }
    }

    private void assignedIn(List<? extends StatementTree> statements, ExecutableElement constructor,
                            Map<String, ConstructorSlot> slots) {
        for (StatementTree statement : statements) {
            assignmentIn(statement).ifPresent(assignment -> bind(assignment, constructor, slots));
        }
    }

    private void bind(AssignmentTree assignment, ExecutableElement constructor, Map<String, ConstructorSlot> slots) {
        var field = ownFieldOf(assignment.getVariable(), constructor);
        if (field.isEmpty()) return;

        var parameter = parameterOf(assignment.getExpression(), constructor);
        if (parameter.isEmpty()) {
            slots.remove(nameOf(field.get()));
            return;
        }

        slots.put(nameOf(field.get()), new ConstructorSlot(nameOf(parameter.get()), targetOf(field.get())));
    }

    private Map<String, ConstructorSlot> throughDelegation(TreePath callPath, ExecutableElement constructor) {
        if (!(javac.elementOf(callPath) instanceof ExecutableElement delegate)) return Map.of();
        if (!(callPath.getLeaf() instanceof MethodInvocationTree call)) return Map.of();
        if (delegate.isVarArgs()) return Map.of();

        var bindings = sourceBindingOf(delegate).parameters();
        var arguments = call.getArguments();

        var slots = new LinkedHashMap<String, ConstructorSlot>();
        for (int i = 0; i < arguments.size() && i < bindings.size(); i++) {
            var parameter = parameterOf(arguments.get(i), constructor);
            if (parameter.isEmpty()) continue;

            for (Target target : bindings.get(i).targets()) {
                slots.put(target.field(), new ConstructorSlot(nameOf(parameter.get()), target));
            }
        }

        return slots;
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
        return new PropField(nameOf(field), javac.typeRefOf(field.asType()), isCallback(field), null);
    }

    private boolean isFunctionalInterface(TypeMirror type) {
        return javac.typeOf(type)
                .flatMap(javac::singleAbstractMethod)
                .isPresent();
    }

    private List<String> parameterTypesOf(ExecutableElement constructor) {
        return constructor.getParameters().stream()
                .map(parameter -> javac.erasedName(parameter.asType()))
                .toList();
    }

    private static List<ParameterBinding> bindingsOf(ExecutableElement constructor, Map<String, ConstructorSlot> slots) {
        var byParameter = new LinkedHashMap<String, List<Target>>();
        for (var slot : slots.values()) {
            byParameter.computeIfAbsent(slot.parameter(), it -> new ArrayList<>()).add(slot.target());
        }

        return constructor.getParameters().stream()
                .map(parameter -> byParameter.getOrDefault(nameOf(parameter), List.of()))
                .map(ParameterBinding::new)
                .toList();
    }

    private static Target targetOf(VariableElement field) {
        if (field.getAnnotation(State.class) != null) return new Target.StateSeed(nameOf(field));
        if (field.getAnnotation(Bound.class) != null) return new Target.Bound(nameOf(field));

        return new Target.Prop(nameOf(field));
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

    private static Set<String> propFields(List<ConstructorBinding> constructors) {
        return constructors.stream()
                .flatMap(constructor -> constructor.parameters().stream())
                .flatMap(parameter -> parameter.targets().stream())
                .filter(target -> target instanceof Target.Prop)
                .map(Target::field)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static List<VariableElement> fieldsOf(ExecutableElement constructor) {
        return constructor.getEnclosingElement() instanceof TypeElement owner
                ? ElementFilter.fieldsIn(owner.getEnclosedElements()) : List.of();
    }

    private static String nameOf(VariableElement variable) {
        return variable.getSimpleName().toString();
    }

    private boolean isForeign(TypeElement owner) {
        return javac.pathOf(owner) == null;
    }


}