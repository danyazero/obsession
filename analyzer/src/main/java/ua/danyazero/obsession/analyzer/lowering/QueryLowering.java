package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.QueryField;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.util.ElementFilter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

class QueryLowering {

    private final Javac javac;
    private final NameChecks names;
    private final RunLowering runs;
    private final Constructors constructors;
    private final Diagnostics diagnostics;

    QueryLowering(Javac javac, NameChecks names, ValueLowering values, Constructors constructors, Diagnostics diagnostics) {
        this.javac = javac;
        this.names = names;
        this.constructors = constructors;
        this.diagnostics = diagnostics;
        this.runs = new RunLowering(javac, values, diagnostics);
    }

    List<QueryField> lower(TypeElement type, Owner unit) {
        var queries = new ArrayList<QueryField>();
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            if (javac.isQuery(field.asType()) && !isMisplaced(type, field, unit)) {
                query(field, unit).ifPresent(queries::add);
            }
        }

        return queries;
    }

    private Optional<QueryField> query(VariableElement field, Owner unit) {
        var name = field.getSimpleName().toString();
        var path = javac.pathOf(field);
        if (!(path.getLeaf() instanceof VariableTree declaration) || declaration.getInitializer() == null) return Optional.empty();
        if (names.reportUnresolved(path)) return Optional.empty();

        var made = new TreePath(path, declaration.getInitializer());
        if (!(made.getLeaf() instanceof MethodInvocationTree of) || !isQueryOf(made)) {
            diagnostics.error(made, ErrorCode.QUERY_CHAIN, name);
            return Optional.empty();
        }

        var argument = new TreePath(made, of.getArguments().getFirst());
        var scope = lambdaScope(argument, unit);
        if (scope.isEmpty()) {
            diagnostics.error(argument, ErrorCode.QUERY_LAMBDA, name);
            return Optional.empty();
        }

        return ActionLowering.value(javac, diagnostics, name, scope.get())
                .flatMap(copy -> query(name, valueTypeOf(made), copy, scope.get()));
    }

    private Optional<QueryField> query(String name, TypeRef type, CopiedAction copy, Scope scope) {
        var action = copy.action();
        scope.owner().addAction(action);

        var dependencies = action.dependencies().stream()
                .map(ActionVariable::type)
                .map(QueryLowering::erasedName)
                .toList();

        return runs.arguments(copy, scope)
                .map(it -> new QueryField(name, type, action.name(), dependencies, it, 0, null));
    }

    private Optional<Scope> lambdaScope(TreePath argument, Owner unit) {
        if (!(argument.getLeaf() instanceof LambdaExpressionTree lambda) || !(lambda.getBody() instanceof ExpressionTree body)) {
            return Optional.empty();
        }

        var dependencies = new HashSet<VariableElement>();
        for (var parameter : lambda.getParameters()) {
            if (javac.elementOf(new TreePath(argument, parameter)) instanceof VariableElement dependency) {
                dependencies.add(dependency);
            }
        }
        var scope = new Scope(unit, new TreePath(argument, body), false, false, dependencies);

        return Uses.any(javac, dependencies, scope.path()) ? Optional.of(scope) : Optional.empty();
    }

    private TypeRef valueTypeOf(TreePath made) {
        return javac.expressionTypeOf(made) instanceof DeclaredType query && !query.getTypeArguments().isEmpty()
                ? javac.typeRefOf(query.getTypeArguments().getFirst())
                : TypeRef.OBJECT;
    }

    private boolean isMisplaced(TypeElement type, VariableElement field, Owner unit) {
        var name = field.getSimpleName().toString();
        if (!unit.isReactive()) return error(field, ErrorCode.QUERY_STATIC_COMPONENT, unit.getQualifiedName(), name);
        if (constructors.propOf(type, name).isPresent()) return error(field, ErrorCode.QUERY_AS_VALUE, name);
        if (field.getAnnotation(State.class) != null) return error(field, ErrorCode.QUERY_FIELD_STATE, name);

        return !hasModifiersOfAQuery(field) && error(field, ErrorCode.QUERY_FIELD_MODIFIERS, name);
    }

    private boolean error(VariableElement field, ErrorCode code, Object... arguments) {
        diagnostics.error(javac.pathOf(field), code, arguments);

        return true;
    }

    private boolean isQueryOf(TreePath call) {
        return javac.elementOf(call) instanceof ExecutableElement method
               && method.getModifiers().contains(Modifier.STATIC)
               && javac.isQuery(method.getEnclosingElement().asType());
    }

    private static String erasedName(TypeRef type) {
        return type instanceof TypeRef.Declared declared ? declared.qualifiedName() : type.text();
    }

    private static boolean hasModifiersOfAQuery(VariableElement field) {
        var modifiers = field.getModifiers();

        return modifiers.contains(Modifier.FINAL) && !modifiers.contains(Modifier.STATIC) && !modifiers.contains(Modifier.PRIVATE);
    }
}
