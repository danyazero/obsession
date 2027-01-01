package ua.danyazero.obsession.analyzer.lowering;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.*;
import javax.lang.model.util.ElementFilter;

import com.sun.source.tree.*;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.analyzer.*;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.style.Styles;
import ua.danyazero.obsession.api.Head;
import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.HeadBlueprint;
import ua.danyazero.obsession.blueprint.HeadUnit;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.StateField;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LetExpression;

public class ComponentLowering {

    private static final String REACTIVE_COMPONENT = "ua.danyazero.obsession.api.component.ReactiveComponent";
    private static final String STATIC_COMPONENT = "ua.danyazero.obsession.api.component.StaticComponent";

    private final Javac javac;
    private final NameChecks names;
    private final ViewLowering views;
    private final ValueLowering values;
    private final LocalLowering locals;
    private final LoaderLowering loaders;
    private final QueryLowering queries;
    private final WidgetRefLowering widgets;
    private final ComponentChecks checks;
    private final PageLowering pages;
    private final Styles styles;
    private final Constructors constructors;
    private final Diagnostics diagnostics;

    public ComponentLowering(
            Javac javac,
            ViewLowering views,
            ValueLowering values,
            Styles styles,
            Constructors constructors,
            Diagnostics diagnostics
    ) {
        this.javac = javac;
        this.views = views;
        this.values = values;
        this.styles = styles;
        this.constructors = constructors;
        this.diagnostics = diagnostics;
        this.names = new NameChecks(javac, diagnostics);
        this.locals = new LocalLowering(javac, values, diagnostics);
        this.loaders = new LoaderLowering(javac, constructors, diagnostics);
        this.queries = new QueryLowering(javac, names, values, constructors, diagnostics);
        this.widgets = new WidgetRefLowering(javac, diagnostics);
        this.checks = new ComponentChecks(javac, constructors, diagnostics);
        this.pages = new PageLowering(javac, diagnostics);
    }

    public LoweredUnit lower(TypeElement type) {
        if (isHeadComponent(type)) {
            return new LoweredUnit(new HeadUnit(lowerHead(type)), List.of());
        }

        var unit = new Owner(type.getQualifiedName().toString(), isReactive(type));
        var blueprint = lowerComponent(type, unit);

        return new LoweredUnit(new ComponentUnit(blueprint), unit.actions());
    }

    public boolean isComponent(TypeElement type) {
        return javac.isAssignable(type.asType(), REACTIVE_COMPONENT)
               || javac.isAssignable(type.asType(), STATIC_COMPONENT);
    }

    public boolean isHeadComponent(TypeElement type) {
        return javac.isHeadComponent(type.asType());
    }

    private ComponentBlueprint lowerComponent(TypeElement type, Owner unit) {
        var view = viewOf(type, unit);

        var queries = this.queries.lower(type, unit);
        var widgets = this.widgets.fields(type, unit, view);

        checks.reportComponent(type);

        return new ComponentBlueprint(
                unit.getQualifiedName(),
                type.getSimpleName().toString(),
                javac.fileOf(type),
                unit.isReactive(),
                pages.lower(type),
                pageHeadOf(type),
                stateOf(type, unit),
                propsOf(type, unit),
                constructors.of(type),
                loaders.lower(type),
                queries,
                styles.rulesOf(unit.getQualifiedName()),
                unit.sharedConstants(),
                unit.functions(),
                widgets,
                view
        );
    }

    private HeadBlueprint lowerHead(TypeElement type) {
        var unit = new Owner(type.getQualifiedName().toString(), false);
        var view = viewOf(type, unit);

        queries.lower(type, unit);
        widgets.fields(type, unit, view);
        checks.reportHead(type);

        return new HeadBlueprint(
                unit.getQualifiedName(),
                type.getSimpleName().toString(),
                javac.fileOf(type),
                propsOf(type, unit),
                constructors.of(type),
                view
        );
    }

    private Expression pageHeadOf(TypeElement type) {
        var methods = headMethodsOf(type);
        if (methods.isEmpty()) return null;

        var name = type.getQualifiedName().toString();
        if (type.getAnnotation(Page.class) == null) {
            for (var method : methods) {
                diagnostics.error(javac.pathOf(method), ErrorCode.PAGE_HEAD_NOT_ON_PAGE, name, method.getSimpleName().toString());
            }
            return Expression.ERROR;
        }

        var head = methods.getFirst();
        for (var other : methods.subList(1, methods.size())) {
            diagnostics.error(javac.pathOf(other), ErrorCode.PAGE_HEAD_DUPLICATE, name,
                    head.getSimpleName().toString(), other.getSimpleName().toString());
        }
        if (!isHeadMethod(head)) {
            return diagnostics.error(javac.pathOf(head), ErrorCode.PAGE_HEAD_SIGNATURE, head.getSimpleName().toString());
        }

        return viewOf(type, bodyScopeOf(head, new Owner(name, false)));
    }

    private boolean isHeadMethod(ExecutableElement method) {
        return javac.isHeadView(method.getReturnType()) && method.getParameters().isEmpty();
    }

    private static List<ExecutableElement> headMethodsOf(TypeElement type) {
        return ElementFilter.methodsIn(type.getEnclosedElements()).stream()
                .filter(it -> it.getAnnotation(Head.class) != null)
                .toList();
    }

    private List<StateField> stateOf(TypeElement type, Owner unit) {
        return ElementFilter.fieldsIn(type.getEnclosedElements()).stream()
                .filter(it -> it.getAnnotation(State.class) != null && !javac.isQuery(it.asType()) && !javac.isWidgetRef(it.asType()))
                .map(it -> state(type, it, unit))
                .filter(it -> unit.usesField(it.name()))
                .toList();
    }

    private Expression initializerOf(TypeElement type, VariableElement field, Owner unit) {
        var path = javac.pathOf(field);
        if (
                !(path.getLeaf() instanceof VariableTree declaration)
                || declaration.getInitializer() == null
        ) {
            return null;
        }
        if (names.reportUnresolved(path)) return Expression.ERROR;

        var reads = FieldReads.of(javac, type, new TreePath(path, declaration.getInitializer()));
        for (var read : reads) {
            diagnostics.error(
                    read,
                    ErrorCode.COMPONENT_STATE_INIT_READS_FIELD,
                    field.getSimpleName().toString(),
                    javac.elementOf(read).getSimpleName().toString()
            );
        }
        if (!reads.isEmpty()) {
            return Expression.ERROR;
        }

        return values.lowerAssigned(declaration.getInitializer(), field.asType(), new Scope(unit, path));
    }

    private List<PropField> propsOf(TypeElement type, Owner unit) {
        var props = new ArrayList<PropField>();
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            constructors.propOf(type, field.getSimpleName().toString())
                    .map(prop -> prop.withInitializer(propInitializer(type, field, unit)))
                    .ifPresent(props::add);
        }

        return props;
    }

    private Expression propInitializer(TypeElement type, VariableElement field, Owner unit) {
        var name = field.getSimpleName().toString();
        if (!unit.usesField(name)) return null;

        var initializer = initializerOf(type, field, unit);

        return isListWithoutOwner(field, initializer)
                ? diagnostics.error(javac.pathOf(field), ErrorCode.VALUE_LIST_WITHOUT_OWNER, name)
                : initializer;
    }

    private Expression viewOf(TypeElement type, Owner unit) {
        if (type.getNestingKind().isNested()) {
            return diagnostics.error(javac.pathOf(type), ErrorCode.COMPONENT_NESTED, unit.getQualifiedName(), type.getEnclosingElement().toString());
        }

        var render = renderOf(type);
        if (render.isEmpty()) {
            return diagnostics.error(javac.pathOf(type), ErrorCode.COMPONENT_RENDER_MISSING, unit.getQualifiedName());
        }

        var scope = bodyScopeOf(render.get(), unit);
        var view = viewOf(type, scope);
        if (!view.isError()) reportUnusedContent(type, unit, scope);

        return view;
    }

    private Scope bodyScopeOf(ExecutableElement method, Owner unit) {
        var declaration = javac.declarationOf(method);

        return new Scope(unit, new TreePath(declaration, javac.bodyOf(declaration))).insideView();
    }

    private StateField state(TypeElement type, VariableElement field, Owner unit) {
        return new StateField(
                field.getSimpleName().toString(),
                javac.typeRefOf(field.asType()),
                initializerOf(type, field, unit)
        );
    }

    private Expression viewOf(TypeElement type, Scope scope) {
        if (names.reportUnresolved(scope.path())) return Expression.ERROR;

        var statements = ((BlockTree) scope.path().getLeaf()).getStatements();
        var declarations = new ArrayList<VariableTree>();
        for (var statement : statements.subList(0, statements.size() - 1)) {
            if (!(statement instanceof VariableTree declaration)) {
                return diagnostics.error(scope.advance(statement), ErrorCode.VIEW_SHAPE, statement.getKind());
            }
            declarations.add(declaration);
        }
        if (!(statements.getLast() instanceof ReturnTree returned)) {
            return diagnostics.error(scope.advance(statements.getLast()), ErrorCode.VIEW_SHAPE, statements.getLast().getKind());
        }

        var bindings = locals.lower(type, declarations, scope);
        var view = views.lower(returned.getExpression(), scope.at(returned));
        if (view.isError() || bindings.isEmpty()) return view;

        return new LetExpression(bindings, view, bindings.getFirst().position());
    }

    private static Optional<ExecutableElement> renderOf(TypeElement type) {
        return ElementFilter.methodsIn(type.getEnclosedElements()).stream()
                .filter(it -> it.getSimpleName().contentEquals("render"))
                .filter(it -> it.getParameters().isEmpty())
                .filter(it -> !it.getModifiers().contains(Modifier.ABSTRACT))
                .findFirst();
    }

    private boolean isListWithoutOwner(VariableElement field, Expression initializer) {
        return initializer != null && !initializer.isError() && javac.isReactiveList(field.asType()) && !ListLowering.hasOwner(initializer);
    }

    private boolean isReactive(TypeElement type) {
        if (javac.isAssignable(type.asType(), REACTIVE_COMPONENT)) return true;
        if (javac.isAssignable(type.asType(), STATIC_COMPONENT)) return false;

        throw new IllegalStateException("Not a component: " + type.getQualifiedName());
    }

    private void reportUnusedContent(TypeElement type, Owner unit, Scope scope) {
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            var name = field.getSimpleName().toString();
            if (
                    !field.getModifiers().contains(Modifier.STATIC)
                    && javac.isElement(field.asType())
                    && constructors.propOf(type, name).isPresent()
                    && !unit.showsSlot(name)
            ) {
                diagnostics.warning(scope.path(), ErrorCode.VIEW_SLOT_UNUSED, name);
            }
        }
    }
}
