package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.list.RefReads;
import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart;

import javax.lang.model.element.*;
import javax.lang.model.type.DeclaredType;
import java.util.*;

public final class ActionCopy extends TreePathScanner<Void, Void> {

    private final Javac javac;
    private final String source;
    private final Set<? extends Element> dependencies;

    private final Map<String, ActionVariable> dependencyVariables = new LinkedHashMap<>();
    private final Map<String, ActionVariable> argumentVariables = new LinkedHashMap<>();
    private final Map<String, TreePath> reads = new HashMap<>();
    private final Set<Element> declared = new HashSet<>();
    private final List<CodePart> parts = new ArrayList<>();
    private int copied;

    private ActionCopy(Javac javac, TreePath statement, Set<? extends Element> dependencies) {
        this.javac = javac;
        this.dependencies = dependencies;
        this.source = javac.sourceOf(statement);
    }

    static Optional<CopiedAction> of(Javac javac, String name, TreePath statement, Set<? extends Element> dependencies) {
        var copy = new ActionCopy(javac, statement, dependencies);
        var position = javac.positionOf(statement);

        var action = switch (statement.getLeaf()) {
            case VariableTree declaration when declaration.getInitializer() != null
                                               && javac.elementOf(statement) instanceof VariableElement local ->
                    copy.written(name, position, local, new TreePath(statement, declaration.getInitializer()));
            case ExpressionStatementTree expression -> copy.expression(name, position, new TreePath(statement, expression.getExpression()));
            case ExpressionTree ignored -> copy.expression(name, position, statement);
            default -> throw new IllegalArgumentException("A server statement is an expression or a declaration with a value, but it is " + statement.getLeaf().getKind());
        };

        return Optional.ofNullable(action)
                .map(it -> new CopiedAction(it, copy.reads));
    }

    static Optional<CopiedAction> value(Javac javac, String name, Scope scope) {
        var copy = new ActionCopy(javac, scope.path(), scope.dependencies());
        copy.code(scope.path());

        var action = copy.action(
                name,
                javac.positionOf(scope.path()),
                javac.printedName(javac.typeOf(scope)),
                ActionResult.VALUE
        );

        return Optional.ofNullable(action)
                .map(it -> new CopiedAction(it, copy.reads));
    }

    @Override
    public Void visitVariable(VariableTree node, Void unused) {
        declared.add(javac.elementOf(getCurrentPath()));

        return super.visitVariable(node, unused);
    }

    @Override
    public Void visitIdentifier(IdentifierTree node, Void unused) {
        name(getCurrentPath());

        return null;
    }

    @Override
    public Void visitMemberSelect(MemberSelectTree node, Void unused) {
        if (Javac.isThis(node.getExpression()) && javac.elementOf(getCurrentPath()) instanceof VariableElement) {
            name(getCurrentPath());
            return null;
        }

        return super.visitMemberSelect(node, unused);
    }

    @Override
    public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
        if (refRead(getCurrentPath(), node)) return null;

        return super.visitMethodInvocation(node, unused);
    }

    private Action expression(String name, Position position, TreePath expression) {
        var target = switch (expression.getLeaf()) {
            case AssignmentTree assignment -> written(new TreePath(expression, assignment.getVariable()));
            case CompoundAssignmentTree assignment -> written(new TreePath(expression, assignment.getVariable()));
            default -> Optional.<VariableElement>empty();
        };
        if (target.isEmpty()) {
            code(expression);
            return action(name, position, null, ActionResult.NONE);
        }

        var code = expression.getLeaf() instanceof AssignmentTree assignment
                ? new TreePath(expression, assignment.getExpression())
                : expression;

        return written(name, position, target.get(), code);
    }

    private Action written(String name, Position position, VariableElement variable, TreePath code) {
        code(code);

        return action(name, position, javac.printedName(variable.asType()), new ActionResult.Written(variable.getSimpleName().toString()));
    }

    private Action action(String name, Position position, String valueType, ActionResult result) {
        if (dependencyVariables.isEmpty()) return null;

        var dependencies = List.copyOf(dependencyVariables.values());
        var arguments = List.copyOf(argumentVariables.values());
        var content = Action.contentOf(dependencies, arguments, parts, valueType, result);

        return new Action(name + "$" + Hash.id(content), position, dependencies, arguments, parts, valueType, result);
    }

    private Optional<VariableElement> written(TreePath target) {
        var named = target.getLeaf() instanceof IdentifierTree
                    || target.getLeaf() instanceof MemberSelectTree select && Javac.isThis(select.getExpression());
        if (!named || !(javac.elementOf(target) instanceof VariableElement variable)) return Optional.empty();
        if (isStatic(variable) || dependencies.contains(variable)) return Optional.empty();

        return isBrowserValue(variable) ? Optional.of(variable) : Optional.empty();
    }

    private void code(TreePath path) {
        copied = (int) javac.offsetOf(path);
        scan(path, null);
        text((int) javac.endOffsetOf(path));
    }

    private void name(TreePath path) {
        switch (javac.elementOf(path)) {
            case VariableElement variable when declared.contains(variable) -> { }
            case VariableElement variable when dependencies.contains(variable) ->
                    replace(path, dependencyVariables, variable.getSimpleName().toString(), javac.printedName(variable.asType()));
            case VariableElement variable when isStatic(variable) && variable.getEnclosingElement() instanceof TypeElement owner ->
                    replace(path, qualified(owner, variable));
            case VariableElement variable when isBrowserValue(variable) ->
                    read(path, variable.getSimpleName().toString(), javac.printedName(variable.asType()));
            case ExecutableElement method when isStatic(method) && path.getLeaf() instanceof IdentifierTree
                                                && method.getEnclosingElement() instanceof TypeElement owner ->
                    replace(path, qualified(owner, method));
            case TypeElement type when path.getLeaf() instanceof IdentifierTree -> replace(path, type.getQualifiedName().toString());
            case null, default -> { }
        }
    }

    private boolean refRead(TreePath path, MethodInvocationTree invocation) {
        if (!invocation.getArguments().isEmpty()) return false;
        if (!(invocation.getMethodSelect() instanceof MemberSelectTree select)) return false;
        if (!(javac.elementOf(new TreePath(path, select)) instanceof ExecutableElement method)) return false;

        var reads = method.getAnnotation(RefReads.class);
        var target = javac.elementOf(new TreePath(new TreePath(path, select), select.getExpression()));
        if (reads == null || !(target instanceof VariableElement variable) || declared.contains(variable) || !isBrowserValue(variable)) {
            return false;
        }
        if (!(variable.asType() instanceof DeclaredType ref)) return false;

        var name = variable.getSimpleName().toString();
        switch (reads.value()) {
            case VALUE -> read(path, name, javac.printedName(ref.getTypeArguments().getFirst()));
            case INDEX -> read(path, name + "$index", "int");
            case FIRST -> read(path, name + "$first", "boolean");
            case LAST -> read(path, name + "$last", "boolean");
        }

        return true;
    }

    private void read(TreePath path, String key, String type) {
        reads.putIfAbsent(key, path);
        replace(path, argumentVariables, key, type);
    }

    private void replace(TreePath path, Map<String, ActionVariable> variables, String key, String type) {
        variables.putIfAbsent(key, new ActionVariable(key, type));
        text((int) javac.offsetOf(path));
        parts.add(new CodePart.Variable(key));
        copied = (int) javac.endOffsetOf(path);
    }

    private void replace(TreePath path, String text) {
        this.text((int) javac.offsetOf(path));
        append(text);
        copied = (int) javac.endOffsetOf(path);
    }

    private void text(int until) {
        if (until > copied) append(source.substring(copied, until));
        copied = Math.max(copied, until);
    }

    private void append(String value) {
        if (!parts.isEmpty() && parts.getLast() instanceof CodePart.Text(String text)) {
            parts.set(parts.size() - 1, new CodePart.Text(text + value));
        } else {
            parts.add(new CodePart.Text(value));
        }
    }

    private static String qualified(TypeElement owner, Element member) {
        return owner.getQualifiedName() + "." + member.getSimpleName();
    }

    private static boolean isBrowserValue(VariableElement variable) {
        return switch (variable.getKind()) {
            case FIELD, LOCAL_VARIABLE, PARAMETER, EXCEPTION_PARAMETER, RESOURCE_VARIABLE, BINDING_VARIABLE -> true;
            default -> false;
        };
    }

    private static boolean isStatic(Element element) {
        return element.getModifiers().contains(Modifier.STATIC);
    }

}
