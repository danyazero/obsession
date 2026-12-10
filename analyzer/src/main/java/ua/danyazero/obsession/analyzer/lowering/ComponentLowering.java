package ua.danyazero.obsession.analyzer.lowering;

import java.util.ArrayList;
import java.util.List;
import javax.lang.model.element.*;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.MirroredTypeException;
import javax.lang.model.util.ElementFilter;

import com.sun.source.tree.*;
import com.sun.source.util.TreePath;
import ua.danyazero.obsession.analyzer.*;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.lowering.style.Styles;
import ua.danyazero.obsession.api.Load;
import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.Loader;
import ua.danyazero.obsession.blueprint.PageConfig;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.StateField;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LetExpression;

public class ComponentLowering {

    private static final String REACTIVE_COMPONENT = "ua.danyazero.obsession.api.component.ReactiveComponent";
    private static final String STATIC_COMPONENT = "ua.danyazero.obsession.api.component.StaticComponent";

    private final Javac javac;
    private final ViewLowering views;
    private final ValueLowering values;
    private final LocalLowering locals;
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
        this.locals = new LocalLowering(javac, values, diagnostics);
    }

    public ComponentBlueprint lower(TypeElement type) {
        var unit = new Owner(type.getQualifiedName().toString(), isReactive(type));
        var view = viewOf(type, unit);

        reportPrivateFields(type);
        reportConstructorBodies(type);

        return new ComponentBlueprint(
            unit.getQualifiedName(),
            type.getSimpleName().toString(),
            javac.fileOf(type),
            unit.isReactive(),
            pageOf(type),
            stateOf(type, unit),
            propsOf(type),
            constructors.of(type),
            loadersOf(type),
            styles.rulesOf(unit.getQualifiedName()),
            view
        );
    }

    public boolean isComponent(TypeElement type) {
        return javac.isAssignable(type.asType(), REACTIVE_COMPONENT)
            || javac.isAssignable(type.asType(), STATIC_COMPONENT);
    }

    private PageConfig pageOf(TypeElement type) {
        var page = type.getAnnotation(Page.class);
        if (page == null) return null;

        if (!hasShellConstructor(type)) {
            diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_CONSTRUCTOR_MISSING, type.getQualifiedName().toString());
        }
        if (!PageConfig.isPath(page.path())) {
            diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_PATH_INVALID, type.getQualifiedName().toString(), page.path());
        }

        return new PageConfig(page.path(), page.title(), page.lang(), headOf(type, page));
    }

    private static String headOf(TypeElement type, Page page) {
        try {
            var name = page.head().getCanonicalName();
            return name.equals(STATIC_COMPONENT) ? null : name;
        } catch (MirroredTypeException e) {
            if (
                    e.getTypeMirror() instanceof DeclaredType declared
                    && declared.asElement() instanceof TypeElement element
            ) {
                var name = element.getQualifiedName().toString();
                return name.equals(STATIC_COMPONENT) ? null : name;
            }

            throw new IllegalArgumentException("Cannot read the head of @Page on " + type.getQualifiedName() + ". Expected a class, but got: " + e.getTypeMirror());
        }
    }

    private List<StateField> stateOf(TypeElement type, Owner unit) {
        return ElementFilter.fieldsIn(type.getEnclosedElements()).stream()
            .filter(it -> it.getAnnotation(State.class) != null)
            .map(it -> state(type, it, unit))
            .toList();
    }

    private Expression initOf(TypeElement type, VariableElement field, Owner unit) {
        var path = javac.pathOf(field);
        if (
                !(path.getLeaf() instanceof VariableTree declaration)
                || declaration.getInitializer() == null
        ) {
            return null;
        }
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

        return values.lower(declaration.getInitializer(), new Scope(unit, path));
    }

    private List<PropField> propsOf(TypeElement type) {
        return List.copyOf(constructors.propsOf(type).values());
    }

    private List<Loader> loadersOf(TypeElement type) {
        return ElementFilter.methodsIn(type.getEnclosedElements()).stream()
            .filter(it -> it.getAnnotation(Load.class) != null)
            .map(this::loader)
            .toList();
    }

    private Loader loader(ExecutableElement method) {
        var dependencies = method.getParameters().stream()
            .map(it -> javac.erasedName(it.asType()))
            .toList();

        return new Loader(method.getSimpleName().toString(), dependencies);
    }

    private Expression viewOf(TypeElement type, Owner unit) {
        var render = renderOf(type);
        var declaration = javac.declarationOf(render);
        var body = javac.bodyOf(declaration);

        var scope = new Scope(unit, new TreePath(declaration, body));
        var view = viewOf(type, body, scope);
        if (!view.isError()) reportUnusedContent(type, unit, scope);

        return view;
    }

    private StateField state(TypeElement type, VariableElement field, Owner unit) {
        return new StateField(
                field.getSimpleName().toString(),
                javac.printedName(field.asType()),
                initOf(type, field, unit)
        );
    }

    private Expression viewOf(TypeElement type, BlockTree body, Scope scope) {
        var statements = body.getStatements();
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

    private static ExecutableElement renderOf(TypeElement type) {
        return ElementFilter.methodsIn(type.getEnclosedElements()).stream()
                .filter(it -> it.getSimpleName().contentEquals("render"))
                .filter(it -> it.getParameters().isEmpty())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("A component has no render() method: " + type.getQualifiedName()));
    }

    private boolean hasShellConstructor(TypeElement type) {
        if (type.getModifiers().contains(Modifier.ABSTRACT)) return false;

        return ElementFilter.constructorsIn(type.getEnclosedElements()).stream()
                .anyMatch(it -> it.getParameters().isEmpty() && !it.getModifiers().contains(Modifier.PRIVATE));
    }

    private boolean bindsParameters(StatementTree statement, ExecutableElement constructor) {
        if (!(statement instanceof ExpressionStatementTree expression)) return false;

        return switch (expression.getExpression()) {
            case AssignmentTree assignment -> assignment.getVariable() instanceof MemberSelectTree field
                                              && Javac.isThis(field.getExpression())
                                              && isParameter(assignment.getExpression(), constructor);
            case MethodInvocationTree invocation -> invocation.getMethodSelect() instanceof IdentifierTree name
                                                    && (name.getName().contentEquals("this") || name.getName().contentEquals("super"))
                                                    && invocation.getArguments().stream().allMatch(it -> isParameter(it, constructor));
            default -> false;
        };
    }

    private boolean isParameter(ExpressionTree value, ExecutableElement constructor) {
        return value instanceof IdentifierTree identifier
               && constructor.getParameters().stream().anyMatch(it -> it.getSimpleName().contentEquals(identifier.getName()));
    }

    private boolean isReadByRenderer(TypeElement type, VariableElement field) {
        if (field.getAnnotation(State.class) != null) return true;
        if (javac.isElement(field.asType())) return false;

        return constructors.propOf(type, field.getSimpleName().toString())
                .filter(it -> !it.isCallback())
                .isPresent();
    }

    private boolean isReactive(TypeElement type) {
        if (javac.isAssignable(type.asType(), REACTIVE_COMPONENT)) return true;
        if (javac.isAssignable(type.asType(), STATIC_COMPONENT)) return false;

        throw new IllegalStateException("Not a component: " + type.getQualifiedName());
    }

    private void reportConstructorBodies(TypeElement type) {
        var path = javac.pathOf(type);
        if (!(path.getLeaf() instanceof ClassTree component)) throw new IllegalArgumentException();

        for (var member : component.getMembers()) {
            var at = new TreePath(path, member);
            if (member instanceof BlockTree block && !block.isStatic()) {
                diagnostics.error(at, ErrorCode.COMPONENT_CONSTRUCTOR_BODY);
            } else if (
                    member instanceof MethodTree method
                    && javac.elementOf(at) instanceof ExecutableElement constructor
                    && constructor.getKind() == ElementKind.CONSTRUCTOR
            ) {
                var body = new TreePath(at, method.getBody());
                for (var statement : method.getBody().getStatements()) {
                    if (!bindsParameters(statement, constructor)) {
                        diagnostics.error(new TreePath(body, statement), ErrorCode.COMPONENT_CONSTRUCTOR_BODY);
                    }
                }
            }
        }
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

    private void reportPrivateFields(TypeElement type) {
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            var name = field.getSimpleName().toString();
            if (field.getModifiers().contains(Modifier.PRIVATE) && isReadByRenderer(type, field)) {
                diagnostics.error(javac.pathOf(field), ErrorCode.COMPONENT_FIELD_PRIVATE, name);
            }
        }
    }
}