package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.QueryUseKind;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.lang.model.element.*;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import java.util.*;

public final class ActionLowering extends TreePathScanner<Boolean, Void> {

    private final Javac javac;
    private final String source;
    private final String packageName;
    private final NameChecks nameChecks;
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
        var unit = scope.path().getCompilationUnit().getPackageName();
        this.packageName = unit == null ? "" : unit.toString();
        this.nameChecks = new NameChecks(javac, diagnostics);
    }

    static Optional<CopiedAction> lower(Javac javac, Diagnostics diagnostics, String name, Scope scope) {
        var copy = new ActionLowering(javac, diagnostics, scope);
        var statement = scope.path();
        var position = javac.positionOf(statement);

        var action = switch (statement.getLeaf()) {
            case VariableTree declaration when declaration.getInitializer() != null
                                               && javac.elementOf(statement) instanceof VariableElement local ->
                    copy.declared(name, position, local, new TreePath(statement, declaration.getInitializer()));
            case ExpressionStatementTree expression ->
                    copy.expression(name, position, new TreePath(statement, expression.getExpression()));
            case ExpressionTree ignored -> copy.expression(name, position, statement);
            default ->
                    throw new IllegalArgumentException("A server statement is an expression or a declaration with a value, but it is " + statement.getLeaf().getKind());
        };

        return action.map(it -> new CopiedAction(it, copy.reads));
    }

    static Optional<CopiedAction> value(Javac javac, Diagnostics diagnostics, String name, Scope scope) {
        var copy = new ActionLowering(javac, diagnostics, scope);
        var type = javac.typeOf(scope);
        if (new NameChecks(javac, diagnostics).reportUntyped(scope.path())) return Optional.empty();
        if (copy.code(List.of(scope.path())) || copy.inaccessibleType(scope.path(), type)) return Optional.empty();

        var action = copy.action(name, javac.positionOf(scope.path()), javac.typeRefOf(type), ActionResult.VALUE);

        return Optional.of(new CopiedAction(action, copy.reads));
    }

    @Override
    public Boolean visitVariable(VariableTree node, Void unused) {
        declared.add(javac.elementOf(getCurrentPath()));

        return super.visitVariable(node, unused);
    }

    @Override
    public Boolean visitIdentifier(IdentifierTree node, Void unused) {
        if (isSelf(node.getName())) return error(getCurrentPath(), ErrorCode.STMT_RUN_THIS, node.getName().toString());

        return name(getCurrentPath());
    }

    @Override
    public Boolean visitMemberSelect(MemberSelectTree node, Void unused) {
        var path = getCurrentPath();
        if (isSelf(node.getIdentifier())) return error(path, ErrorCode.STMT_RUN_THIS, node.toString());
        if (node.getExpression() instanceof IdentifierTree receiver && isSelf(receiver.getName())) {
            return switch (javac.elementOf(path)) {
                case VariableElement ignored -> name(path);
                case ExecutableElement method ->
                        error(path, ErrorCode.STMT_RUN_INSTANCE_METHOD, method.getSimpleName().toString());
                case null, default -> error(path, ErrorCode.STMT_RUN_THIS, receiver.getName().toString());
            };
        }

        return reduce(super.visitMemberSelect(node, unused), inaccessible(path, javac.elementOf(path)));
    }

    @Override
    public Boolean visitMethodInvocation(MethodInvocationTree node, Void unused) {
        var path = getCurrentPath();
        var own = javac.variableOf(path);
        if (own.isPresent()) return read(path, own.get().getSimpleName().toString(), own.get().asType());

        if (reportClientFunction(path)) return true;

        var changed = isBrowserChange(node) && error(path, ErrorCode.STMT_RUN_BROWSER_CHANGE, node.getMethodSelect().toString());

        return browserKey(path, node)
                .map(s -> reduce(
                        changed,
                        read(path, s, javac.expressionTypeOf(path))
                ))
                .orElseGet(() -> reduce(
                        changed,
                        super.visitMethodInvocation(node, unused)
                ));

    }

    @Override
    public Boolean visitMemberReference(MemberReferenceTree node, Void unused) {
        return reportClientFunction(getCurrentPath()) || super.visitMemberReference(node, unused);
    }

    @Override
    public Boolean visitNewClass(NewClassTree node, Void unused) {
        var hidden = isHidden(javac.elementOf(getCurrentPath()))
                     && error(getCurrentPath(), ErrorCode.STMT_RUN_HIDDEN_MEMBER, node.getIdentifier().toString());

        return reduce(hidden, super.visitNewClass(node, unused));
    }

    @Override
    public Boolean visitClass(ClassTree node, Void unused) {
        var name = getCurrentPath().getParentPath().getLeaf() instanceof NewClassTree created
                ? "new " + created.getIdentifier()
                : node.getSimpleName().toString();

        return error(getCurrentPath(), ErrorCode.STMT_RUN_LOCAL_CLASS, name);
    }

    @Override
    public Boolean visitAssignment(AssignmentTree node, Void unused) {
        var assigned = outerAssignment(node.getVariable());

        return reduce(assigned, super.visitAssignment(node, unused));
    }

    @Override
    public Boolean visitCompoundAssignment(CompoundAssignmentTree node, Void unused) {
        var assigned = outerAssignment(node.getVariable());

        return reduce(assigned, super.visitCompoundAssignment(node, unused));
    }

    @Override
    public Boolean visitUnary(UnaryTree node, Void unused) {
        var assigned = switch (node.getKind()) {
            case PREFIX_INCREMENT, PREFIX_DECREMENT, POSTFIX_INCREMENT, POSTFIX_DECREMENT ->
                    outerAssignment(node.getExpression());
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
        var code = switch (expression.getLeaf()) {
            case AssignmentTree assignment when target.isPresent() -> List.of(new TreePath(expression, assignment.getExpression()));
            case AssignmentTree assignment -> sidesOf(assignment.getVariable(), assignment.getExpression(), expression);
            case CompoundAssignmentTree assignment -> sidesOf(assignment.getVariable(), assignment.getExpression(), expression);
            default -> List.of(expression);
        };
        if (target.isPresent()) return written(name, position, target.get(), code);

        return code(code) ? Optional.empty() : Optional.of(action(name, position, null, ActionResult.NONE));
    }

    private Optional<Action> declared(String name, Position position, VariableElement local, TreePath value) {
        if (nameChecks.reportUntyped(value)) return Optional.empty();

        return written(name, position, local, List.of(value));
    }

    private Optional<Action> written(String name, Position position, VariableElement variable, List<TreePath> code) {
        if (code(code) || inaccessibleType(code.getFirst(), variable.asType())) return Optional.empty();

        return Optional.of(action(name, position, javac.typeRefOf(variable.asType()), new ActionResult.Written(variable.getSimpleName().toString())));
    }

    private Action action(String name, Position position, TypeRef valueType, ActionResult result) {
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

    private boolean code(List<TreePath> code) {
        copied = (int) javac.offsetOf(code.getFirst());
        var reported = false;
        for (var part : code) {
            reported = reduce(reported, scan(part, null));
        }
        text((int) javac.endOffsetOf(code.getLast()));

        return reported;
    }

    private boolean name(TreePath path) {
        var identifier = path.getLeaf() instanceof IdentifierTree;

        return switch (javac.elementOf(path)) {
            case VariableElement variable when declared.contains(variable) -> false;
            case VariableElement variable when dependencies.contains(variable) ->
                    replace(path, dependencyVariables, variable.getSimpleName().toString(), variable.asType());
            case VariableElement variable when javac.isWidgetRef(variable.asType()) ->
                    error(path, ErrorCode.STMT_RUN_WIDGET, variable.getSimpleName().toString());
            case VariableElement variable when isStatic(variable) && variable.getEnclosingElement() instanceof TypeElement owner ->
                    replace(path, variable, qualified(owner, variable));
            case VariableElement variable when isBrowserValue(variable) ->
                    read(path, variable.getSimpleName().toString(), variable.asType());
            case ExecutableElement method when identifier && !isStatic(method) ->
                    error(path, ErrorCode.STMT_RUN_INSTANCE_METHOD, method.getSimpleName().toString());
            case ExecutableElement method when identifier && method.getEnclosingElement() instanceof TypeElement owner ->
                    replace(path, method, qualified(owner, method));
            case TypeElement type when identifier -> replace(path, type, type.getQualifiedName().toString());
            case null -> false;
            case Element element -> inaccessible(path, element);
        };
    }

    private Optional<String> browserKey(TreePath path, MethodInvocationTree invocation) {
        if (!invocation.getArguments().isEmpty()) return Optional.empty();
        if (!(invocation.getMethodSelect() instanceof MemberSelectTree select)) return Optional.empty();
        if (!(javac.elementOf(new TreePath(path, select)) instanceof ExecutableElement method)) return Optional.empty();

        return suffixOf(method)
                .flatMap(suffix -> javac.variableOf(new TreePath(new TreePath(path, select), select.getExpression()))
                        .filter(it -> !declared.contains(it) && isBrowserValue(it))
                        .map(it -> it.getSimpleName() + suffix));
    }

    private boolean read(TreePath path, String key, TypeMirror type) {
        reads.putIfAbsent(key, path);

        return replace(path, argumentVariables, key, type);
    }

    private boolean replace(TreePath path, Map<String, ActionVariable> variables, String key, TypeMirror type) {
        var first = !variables.containsKey(key);
        variables.putIfAbsent(key, new ActionVariable(key, javac.typeRefOf(type)));
        text((int) javac.offsetOf(path));
        parts.add(new CodePart.Variable(key));
        copied = (int) javac.endOffsetOf(path);

        return first && inaccessibleType(path, type);
    }

    private boolean replace(TreePath path, Element element, String text) {
        this.text((int) javac.offsetOf(path));
        append(text);
        copied = (int) javac.endOffsetOf(path);

        return inaccessible(path, element);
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

    private static Optional<String> suffixOf(ExecutableElement method) {
        if (Marker.QUERY_USE.isOn(method, QueryUseKind.DATA)) return Optional.of("");

        return Marker.REF_READ.of(method).map(it -> switch (it) {
            case VALUE -> "";
            case INDEX -> "$index";
            case FIRST -> "$first";
            case LAST -> "$last";
        });
    }

    private static List<TreePath> sidesOf(ExpressionTree variable, ExpressionTree value, TreePath assignment) {
        return List.of(new TreePath(assignment, variable), new TreePath(assignment, value));
    }

    private static String qualified(TypeElement owner, Element member) {
        return owner.getQualifiedName() + "." + member.getSimpleName();
    }

    private boolean reportClientFunction(TreePath path) {
        var element = javac.elementOf(path);

        return JsCallLowering.isClientFunction(element)
               && error(path, ErrorCode.STMT_RUN_CLIENT_FUNCTION, JsCallLowering.nameOf(element));
    }

    private boolean isBrowserChange(MethodInvocationTree invocation) {
        if (!(invocation.getMethodSelect() instanceof MemberSelectTree select)) return false;
        var selectPath = new TreePath(getCurrentPath(), select);
        if (!(javac.elementOf(selectPath) instanceof ExecutableElement method)) return false;

        var changes = Marker.LIST_CHANGE.isOn(method)
                      || Marker.EDIT_STEP.isOn(method)
                      || Marker.REF_ACTION.isOn(method);

        return changes && !Uses.any(javac, dependencies, new TreePath(selectPath, select.getExpression()));
    }

    private boolean inaccessibleType(TreePath path, TypeMirror type) {
        return switch (type) {
            case DeclaredType declared -> inaccessible(path, declared.asElement())
                                          || declared.getTypeArguments().stream().anyMatch(argument -> inaccessibleType(path, argument));
            case ArrayType array -> inaccessibleType(path, array.getComponentType());
            case WildcardType wildcard ->
                    wildcard.getExtendsBound() != null && inaccessibleType(path, wildcard.getExtendsBound())
                    || wildcard.getSuperBound() != null && inaccessibleType(path, wildcard.getSuperBound());
            default -> false;
        };
    }

    private boolean inaccessible(TreePath path, Element element) {
        return switch (element) {
            case TypeParameterElement parameter ->
                    error(path, ErrorCode.STMT_RUN_TYPE_PARAMETER, parameter.getSimpleName().toString());
            case TypeElement type when type.getNestingKind() == NestingKind.LOCAL || type.getNestingKind() == NestingKind.ANONYMOUS ->
                    error(path, ErrorCode.STMT_RUN_LOCAL_CLASS, type.getSimpleName().toString());
            case Element member when isHidden(member) ->
                    error(path, ErrorCode.STMT_RUN_HIDDEN_MEMBER, member.getSimpleName().toString());
            case null, default -> false;
        };
    }

    private boolean isHidden(Element element) {
        var modifiers = element.getModifiers();
        if (modifiers.contains(Modifier.PRIVATE)) return true;
        if (modifiers.contains(Modifier.PROTECTED) && !javac.packageOf(element).getQualifiedName().contentEquals(packageName))
            return true;

        return element.getEnclosingElement() instanceof TypeElement owner && isHidden(owner);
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

    private static boolean isSelf(Name name) {
        return name.contentEquals("this") || name.contentEquals("super");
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
