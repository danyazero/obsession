package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.list.EditStep;
import ua.danyazero.obsession.api.list.ListAddition;
import ua.danyazero.obsession.api.list.RefActions;
import ua.danyazero.obsession.api.list.RefReads;
import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

import javax.lang.model.element.*;
import javax.lang.model.type.DeclaredType;
import java.util.*;

public final class ActionLowering extends TreePathScanner<Boolean, Void> {

    private final Javac javac;
    private final String source;
    private final Diagnostics diagnostics;
    private final Set<? extends Element> dependencies;

    private final Map<String, ActionVariable> dependencyVariables = new LinkedHashMap<>();
    private final Map<String, ActionVariable> argumentVariables = new LinkedHashMap<>();
    private final Map<String, TreePath> reads = new HashMap<>();
    private final Set<Element> declared = new HashSet<>();
    private final List<CodePart> parts = new ArrayList<>();
    private int copied;

    private ActionLowering(Javac javac, Diagnostics diagnostics, Scope scope) {
        this.javac = javac;
        this.diagnostics = diagnostics;
        this.dependencies = scope.dependencies();
        this.source = javac.sourceOf(scope.path());
    }

    static Optional<CopiedAction> lower(Javac javac, Diagnostics diagnostics, String name, Scope scope) {
        var copy = new ActionLowering(javac, diagnostics, scope);
        var statement = scope.path();
        var position = javac.positionOf(statement);

        var action = switch (statement.getLeaf()) {
            case VariableTree declaration when declaration.getInitializer() != null
                                               && javac.elementOf(statement) instanceof VariableElement local ->
                    copy.written(name, position, local, new TreePath(statement, declaration.getInitializer()));
            case ExpressionStatementTree expression -> copy.expression(name, position, new TreePath(statement, expression.getExpression()));
            case ExpressionTree ignored -> copy.expression(name, position, statement);
            default -> throw new IllegalArgumentException("A server statement is an expression or a declaration with a value, but it is " + statement.getLeaf().getKind());
        };

        return action.map(it -> new CopiedAction(it, copy.reads));
    }

    static Optional<CopiedAction> value(Javac javac, Diagnostics diagnostics, String name, Scope scope) {
        var copy = new ActionLowering(javac, diagnostics, scope);
        if (copy.code(scope.path())) return Optional.empty();

        var action = copy.action(
                name,
                javac.positionOf(scope.path()),
                javac.printedName(javac.typeOf(scope)),
                ActionResult.VALUE
        );

        return Optional.of(new CopiedAction(action, copy.reads));
    }

    @Override
    public Boolean visitVariable(VariableTree node, Void unused) {
        declared.add(javac.elementOf(getCurrentPath()));

        return super.visitVariable(node, unused);
    }

    @Override
    public Boolean visitIdentifier(IdentifierTree node, Void unused) {
        name(getCurrentPath());

        return false;
    }

    @Override
    public Boolean visitMemberSelect(MemberSelectTree node, Void unused) {
        if (Javac.isThis(node.getExpression()) && javac.elementOf(getCurrentPath()) instanceof VariableElement) {
            name(getCurrentPath());
            return false;
        }

        return super.visitMemberSelect(node, unused);
    }

    @Override
    public Boolean visitMethodInvocation(MethodInvocationTree node, Void unused) {
        var changed = isBrowserChange(node) && error(getCurrentPath(), ErrorCode.STMT_RUN_BROWSER_CHANGE, node.getMethodSelect().toString());
        if (refRead(getCurrentPath(), node)) return changed;

        return reduce(changed, super.visitMethodInvocation(node, unused));
    }

    @Override
    public Boolean visitAssignment(AssignmentTree node, Void unused) {
        var assigned = !isWholeStatement(getCurrentPath()) && outerAssignment(node.getVariable());

        return reduce(assigned, super.visitAssignment(node, unused));
    }

    @Override
    public Boolean visitCompoundAssignment(CompoundAssignmentTree node, Void unused) {
        var assigned = !isWholeStatement(getCurrentPath()) && outerAssignment(node.getVariable());

        return reduce(assigned, super.visitCompoundAssignment(node, unused));
    }

    @Override
    public Boolean visitUnary(UnaryTree node, Void unused) {
        var assigned = switch (node.getKind()) {
            case PREFIX_INCREMENT, PREFIX_DECREMENT, POSTFIX_INCREMENT, POSTFIX_DECREMENT -> outerAssignment(node.getExpression());
            default -> false;
        };

        return reduce(assigned, super.visitUnary(node, unused));
    }

    @Override
    public Boolean reduce(Boolean first, Boolean second) {
        return Boolean.TRUE.equals(first) || Boolean.TRUE.equals(second);
    }

    private Optional<Action> expression(String name, Position position, TreePath expression) {
        var target = switch (expression.getLeaf()) {
            case AssignmentTree assignment -> written(new TreePath(expression, assignment.getVariable()));
            case CompoundAssignmentTree assignment -> written(new TreePath(expression, assignment.getVariable()));
            default -> Optional.<VariableElement>empty();
        };
        if (target.isEmpty()) {
            if (code(expression)) return Optional.empty();

            return Optional.of(action(name, position, null, ActionResult.NONE));
        }

        var code = expression.getLeaf() instanceof AssignmentTree assignment
                ? new TreePath(expression, assignment.getExpression())
                : expression;

        return written(name, position, target.get(), code);
    }

    private Optional<Action> written(String name, Position position, VariableElement variable, TreePath code) {
        if (code(code)) return Optional.empty();

        return Optional.of(action(name, position, javac.printedName(variable.asType()), new ActionResult.Written(variable.getSimpleName().toString())));
    }

    private Action action(String name, Position position, String valueType, ActionResult result) {
        if (dependencyVariables.isEmpty()) throw new IllegalStateException("The code of a run uses no dependency");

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

    private boolean code(TreePath path) {
        copied = (int) javac.offsetOf(path);
        var reported = scan(path, null);
        text((int) javac.endOffsetOf(path));

        return Boolean.TRUE.equals(reported);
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

    private static boolean isWholeStatement(TreePath expression) {
        return expression.getParentPath().getLeaf() instanceof ExpressionStatementTree
               || expression.getParentPath().getLeaf() instanceof LambdaExpressionTree;
    }

    private boolean isBrowserChange(MethodInvocationTree invocation) {
        if (!(invocation.getMethodSelect() instanceof MemberSelectTree select)) return false;
        var selectPath = new TreePath(getCurrentPath(), select);
        if (!(javac.elementOf(selectPath) instanceof ExecutableElement method)) return false;

        var changes = method.getAnnotation(ListAddition.class) != null
                      || method.getAnnotation(EditStep.class) != null
                      || method.getAnnotation(RefActions.class) != null;

        return changes && !Uses.any(javac, dependencies, new TreePath(selectPath, select.getExpression()));
    }

    private boolean outerAssignment(ExpressionTree target) {
        var path = new TreePath(getCurrentPath(), target);
        if (!(javac.elementOf(path) instanceof VariableElement variable)) return false;

        var outer = !declared.contains(variable)
                    && !dependencies.contains(variable)
                    && !isStatic(variable)
                    && isBrowserValue(variable);

        return outer && error(path, ErrorCode.STMT_RUN_OUTER_ASSIGNMENT, variable.getSimpleName().toString());
    }

    private boolean error(TreePath path, ErrorCode code, String argument) {
        diagnostics.error(path, code, argument);

        return true;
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
