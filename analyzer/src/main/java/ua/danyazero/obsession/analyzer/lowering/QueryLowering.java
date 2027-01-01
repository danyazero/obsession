package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Place;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.QueryField;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.util.ElementFilter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

class QueryLowering {

    private static final Pattern PAUSE = Pattern.compile("(\\d{1,6})(ms|s)");

    private final Javac javac;
    private final NameChecks names;
    private final RunLowering runs;
    private final ValueLowering values;
    private final Constructors constructors;
    private final Diagnostics diagnostics;

    QueryLowering(Javac javac, NameChecks names, ValueLowering values, Constructors constructors, Diagnostics diagnostics) {
        this.javac = javac;
        this.names = names;
        this.values = values;
        this.constructors = constructors;
        this.diagnostics = diagnostics;
        this.runs = new RunLowering(javac, values, diagnostics);
    }

    List<QueryField> lower(TypeElement type, Owner unit) {
        var queries = new ArrayList<QueryField>();
        var fields = ElementFilter.fieldsIn(type.getEnclosedElements()).stream()
                .filter(it -> javac.isQuery(it.asType()))
                .toList();

        for (int i = 0; i < fields.size(); i++) {
            var field = fields.get(i);
            if (!isMisplaced(type, field, unit) && !readsLater(field, fields.subList(i, fields.size()))) {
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
        var chain = QueryChain.read(javac, made);
        if (chain.isEmpty()) {
            diagnostics.error(made, ErrorCode.QUERY_CHAIN, name);
            return Optional.empty();
        }

        return query(name, chain.get(), unit);
    }

    private Optional<QueryField> query(String name, QueryChain chain, Owner unit) {
        var debounce = chain.debounce()
                .map(it -> pause(name, new Scope(unit, it)))
                .orElse(Optional.of(0));
        var enabled = chain.enabled()
                .map(it -> condition(name, new Scope(unit, it).insideView()))
                .orElse(null);

        var scope = callScope(chain.call(), unit);
        if (scope.isEmpty()) {
            diagnostics.error(chain.call(), ErrorCode.QUERY_LAMBDA, name, "of");
            return Optional.empty();
        }

        var copy = ActionLowering.value(javac, diagnostics, name, scope.get());
        if (copy.isEmpty() || debounce.isEmpty() || enabled != null && enabled.isError()) return Optional.empty();

        return query(name, valueTypeOf(chain.of()), copy.get(), debounce.get(), enabled, scope.get());
    }

    private Optional<QueryField> query(String name, TypeRef type, CopiedAction copy, int debounce, Expression enabled, Scope scope) {
        var action = copy.action();
        scope.owner().addAction(action);

        var dependencies = action.dependencies().stream()
                .map(ActionVariable::type)
                .map(QueryLowering::erasedName)
                .toList();

        return runs.arguments(copy, scope)
                .map(it -> new QueryField(name, type, action.name(), dependencies, it, debounce, enabled));
    }

    private Optional<Integer> pause(String name, Scope scope) {
        var argument = values.lower(scope.path().getLeaf(), scope.at(scope.path().getParentPath()));
        if (argument.isError()) return Optional.empty();

        if (argument instanceof LiteralExpression literal && literal.value() instanceof String text) {
            var pause = PAUSE.matcher(text);
            if (pause.matches()) return Optional.of(Integer.parseInt(pause.group(1)) * (pause.group(2).equals("s") ? 1000 : 1));
        }
        diagnostics.error(scope.path(), ErrorCode.QUERY_DEBOUNCE, name, scope.path().getLeaf());

        return Optional.empty();
    }

    private Expression condition(String name, Scope scope) {
        return scope.path().getLeaf() instanceof LambdaExpressionTree lambda && lambda.getBody() instanceof ExpressionTree body
                ? values.lowerUnboxed(body, scope)
                : diagnostics.error(scope.path(), ErrorCode.QUERY_LAMBDA, name, "enabled");
    }

    private Optional<Scope> callScope(TreePath argument, Owner unit) {
        if (!(argument.getLeaf() instanceof LambdaExpressionTree lambda) || !(lambda.getBody() instanceof ExpressionTree body)) {
            return Optional.empty();
        }

        var dependencies = new HashSet<VariableElement>();
        for (var parameter : lambda.getParameters()) {
            if (javac.elementOf(new TreePath(argument, parameter)) instanceof VariableElement dependency) {
                dependencies.add(dependency);
            }
        }
        var scope = new Scope(unit, new TreePath(argument, body), false, Place.VALUE, dependencies);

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

    private boolean readsLater(VariableElement field, List<VariableElement> later) {
        for (var query : later) {
            if (Uses.any(javac, Set.of(query), javac.pathOf(field))) {
                return error(field, ErrorCode.QUERY_ORDER, field.getSimpleName().toString(), query.getSimpleName().toString());
            }
        }

        return false;
    }

    private boolean error(VariableElement field, ErrorCode code, Object... arguments) {
        diagnostics.error(javac.pathOf(field), code, arguments);

        return true;
    }

    private static String erasedName(TypeRef type) {
        return type instanceof TypeRef.Declared declared ? declared.qualifiedName() : type.text();
    }

    private static boolean hasModifiersOfAQuery(VariableElement field) {
        var modifiers = field.getModifiers();

        return modifiers.contains(Modifier.FINAL) && !modifiers.contains(Modifier.STATIC) && !modifiers.contains(Modifier.PRIVATE);
    }
}
