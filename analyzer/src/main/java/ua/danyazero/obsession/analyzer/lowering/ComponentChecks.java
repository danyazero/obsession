package ua.danyazero.obsession.analyzer.lowering;

import javax.lang.model.element.*;
import javax.lang.model.util.ElementFilter;

import com.sun.source.tree.*;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.api.Bound;
import ua.danyazero.obsession.api.Head;
import ua.danyazero.obsession.api.Load;
import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.PageConfig;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

class ComponentChecks {

    private final Javac javac;
    private final Constructors constructors;
    private final Diagnostics diagnostics;

    ComponentChecks(Javac javac, Constructors constructors, Diagnostics diagnostics) {
        this.javac = javac;
        this.constructors = constructors;
        this.diagnostics = diagnostics;
    }

    void reportComponent(TypeElement type) {
        reportSuperclass(type);
        reportRecord(type);
        reportPrivateFields(type);
        reportPrivateTypes(type);
        reportConstructorBodies(type);
        reportDollarNames(type);
        reportBoundFields(type);
        reportStateHandlers(type);
        reportPage(type);
    }

    void reportHead(TypeElement type) {
        reportComponent(type);
        reportServerParts(type);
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

    private boolean isBoundDeclaration(TypeElement type, VariableElement field, TreePath at) {
        var modifiers = field.getModifiers();
        if (modifiers.contains(Modifier.STATIC) || modifiers.contains(Modifier.FINAL)) return false;
        if (field.getAnnotation(State.class) != null) return false;
        if (at.getLeaf() instanceof VariableTree declaration && declaration.getInitializer() != null) return false;

        return ElementFilter.constructorsIn(type.getEnclosedElements()).stream()
                .allMatch(constructor -> constructors.setsFromParameter(constructor, field));
    }

    private boolean isReadByRenderer(TypeElement type, VariableElement field) {
        if (field.getAnnotation(State.class) != null) return true;
        if (javac.isElement(field.asType())) return false;

        return constructors.propOf(type, field.getSimpleName().toString())
                .filter(it -> !it.isCallback())
                .isPresent();
    }

    private boolean isParameter(ExpressionTree value, ExecutableElement constructor) {
        return value instanceof IdentifierTree identifier
               && constructor.getParameters().stream().anyMatch(it -> it.getSimpleName().contentEquals(identifier.getName()));
    }

    private void reportPage(TypeElement type) {
        var page = type.getAnnotation(Page.class);
        if (page == null) return;

        if (!hasShellConstructor(type)) {
            diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_CONSTRUCTOR_MISSING, type.getQualifiedName().toString());
        }
        if (!PageConfig.isPath(page.path())) {
            diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_PATH_INVALID, type.getQualifiedName().toString(), page.path());
        }
    }

    private void reportSuperclass(TypeElement type) {
        var path = javac.pathOf(type);
        if (!(path.getLeaf() instanceof ClassTree component)) throw new IllegalArgumentException();

        var superclass = component.getExtendsClause();
        if (superclass == null) return;

        diagnostics.error(new TreePath(path, superclass), ErrorCode.COMPONENT_EXTENDS_CLASS,
                type.getQualifiedName().toString(), javac.printedName(type.getSuperclass()));
    }

    private void reportRecord(TypeElement type) {
        if (type.getKind() != ElementKind.RECORD) return;

        var name = type.getQualifiedName().toString();
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            if (VariableLowering.placeKindOf(field).isPresent()) {
                diagnostics.error(javac.pathOf(field), ErrorCode.COMPONENT_RECORD_STATE, name, field.getSimpleName().toString());
            }
        }
        for (var method : ElementFilter.methodsIn(type.getEnclosedElements())) {
            if (javac.isDeclaredAccessor(method)) {
                diagnostics.error(javac.pathOf(method), ErrorCode.COMPONENT_RECORD_ACCESSOR, name, method.getSimpleName().toString());
            }
        }
    }

    private void reportPrivateFields(TypeElement type) {
        if (type.getKind() == ElementKind.RECORD) return;

        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            var name = field.getSimpleName().toString();
            if (field.getModifiers().contains(Modifier.PRIVATE) && isReadByRenderer(type, field)) {
                diagnostics.error(javac.pathOf(field), ErrorCode.COMPONENT_FIELD_PRIVATE, name);
            }
        }
    }

    private void reportPrivateTypes(TypeElement type) {
        for (var nested : ElementFilter.typesIn(type.getEnclosedElements())) {
            if (javac.isComponent(nested.asType()) || javac.isHeadComponent(nested.asType())) continue;

            if (nested.getModifiers().contains(Modifier.PRIVATE)) {
                diagnostics.error(javac.pathOf(nested), ErrorCode.COMPONENT_TYPE_PRIVATE, nested.getQualifiedName().toString());
            }
            reportPrivateTypes(nested);
        }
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

    private void reportBoundFields(TypeElement type) {
        if (type.getKind() == ElementKind.RECORD) return;

        var isReactive = javac.isReactiveComponent(type.asType());
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            if (field.getAnnotation(Bound.class) == null) continue;

            var at = javac.pathOf(field);
            var name = field.getSimpleName().toString();
            if (!isBoundDeclaration(type, field, at)) {
                diagnostics.error(at, ErrorCode.COMPONENT_BOUND_DECLARATION, name);
            }
            if (!isReactive) {
                diagnostics.error(at, ErrorCode.COMPONENT_BOUND_STATIC, type.getQualifiedName().toString());
            }
            if (javac.isReactiveList(field.asType())) {
                diagnostics.error(at, ErrorCode.COMPONENT_BOUND_LIST, name);
            }
        }
    }

    private void reportStateHandlers(TypeElement type) {
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            if (field.getAnnotation(State.class) != null && constructors.isCallback(field)) {
                diagnostics.error(javac.pathOf(field), ErrorCode.COMPONENT_STATE_HANDLER, field.getSimpleName().toString());
            }
        }
    }

    private void reportDollarNames(TypeElement type) {
        var path = javac.pathOf(type);
        if (!(path.getLeaf() instanceof ClassTree component)) throw new IllegalArgumentException();

        var scanner = new TreePathScanner<Void, Void>() {
            @Override
            public Void visitClass(ClassTree tree, Void ignored) {
                report(tree.getSimpleName());
                return super.visitClass(tree, ignored);
            }

            @Override
            public Void visitMethod(MethodTree tree, Void ignored) {
                if (!tree.getName().contentEquals("<init>")) report(tree.getName());
                return super.visitMethod(tree, ignored);
            }

            @Override
            public Void visitVariable(VariableTree tree, Void ignored) {
                report(tree.getName());
                return super.visitVariable(tree, ignored);
            }

            private void report(Name name) {
                if (name.toString().indexOf('$') >= 0) {
                    diagnostics.error(getCurrentPath(), ErrorCode.COMPONENT_NAME_WITH_DOLLAR, name.toString());
                }
            }
        };
        for (var member : component.getMembers()) {
            scanner.scan(new TreePath(path, member), null);
        }
    }

    private void reportServerParts(TypeElement type) {
        var name = type.getQualifiedName().toString();
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            var fieldName = field.getSimpleName().toString();
            if (field.getAnnotation(State.class) != null) {
                diagnostics.error(javac.pathOf(field), ErrorCode.HEAD_COMPONENT_STATE, name, fieldName);
            } else if (constructors.propOf(type, fieldName).filter(PropField::isCallback).isPresent()) {
                diagnostics.error(javac.pathOf(field), ErrorCode.HEAD_COMPONENT_HANDLER, name, fieldName);
            }
        }
        for (var method : ElementFilter.methodsIn(type.getEnclosedElements())) {
            if (method.getAnnotation(Load.class) != null) {
                diagnostics.error(javac.pathOf(method), ErrorCode.HEAD_COMPONENT_LOADER, name, method.getSimpleName().toString());
            }
            if (method.getAnnotation(Head.class) != null) {
                diagnostics.error(javac.pathOf(method), ErrorCode.PAGE_HEAD_NOT_ON_PAGE, name, method.getSimpleName().toString());
            }
        }
    }
}
