package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;
import java.util.function.Function;

public class ExpressionMapper {

    private ExpressionMapper() {
    }

    public static Expression map(Expression node, Function<Expression, Expression> f) {
        return switch (node) {
            case BinaryExpression it -> binary(f, it);
            case TruncatingDivide it -> truncatingDivide(f, it);
            case IntegralRemainder it -> integralRemainder(f, it);
            case JavaDouble it -> javaDouble(f, it);
            case JavaFloat it -> new JavaFloat(f.apply(it.value()));
            case NonNull it -> new NonNull(f.apply(it.value()));
            case NumericCast it -> new NumericCast(it.from(), it.to(), f.apply(it.value()), it.position());
            case ArithmeticResult it -> new ArithmeticResult(it.type(), f.apply(it.value()));
            case AssignmentExpression it -> assignment(f, it);
            case ConditionExpression it -> condition(f, it);
            case ParenthesisExpression it -> parenthesis(f, it);
            case UnaryExpression it -> unary(f, it);
            case MemberExpression it -> member(f, it);
            case Attribute it -> attribute(f, it);
            case EventAttribute it -> eventAttribute(f, it);
            case StyleVariable it -> styleVariable(f, it);
            case TextNode it -> text(f, it);
            case HandlerExpression it -> handler(f, it);
            case BlockExpression it -> block(f, it);
            case ElementNode it -> elementNode(f, it);
            case HeadNode it -> head(f, it);
            case ComponentReference it -> reference(f, it);
            case EachNode it -> each(f, it);
            case LetExpression it -> let(f, it);
            case RefRead it -> refRead(f, it);
            case ItemPlace it -> itemPlace(f, it);
            case RefAction it -> refAction(f, it);
            case RecordPatch it -> recordPatch(f, it);
            case ListQuery it -> listQuery(f, it);
            case ListSize it -> listSize(f, it);
            case ListSnapshot it -> listSnapshot(f, it);
            case ListSum it -> listSum(f, it);
            case RecordValue it -> recordValue(f, it);
            case ListValue it -> listValue(f, it);
            case StandardCall it -> standardCall(f, it);
            case ClientCall it -> new ClientCall(it.function(), all(it.arguments(), Expression.class, f), it.position());
            case IsomorphicCall it -> isomorphicCall(f, it);
            case WidgetMount it -> new WidgetMount(it.function(), all(it.arguments(), Expression.class, f), it.widget(), it.position());
            case WidgetCall it -> widgetCall(f, it);
            case ListAdd it -> listAdd(f, it);
            case ListClear it -> new ListClear(f.apply(it.list()), it.position());
            case ListRemoveIf it -> listRemoveIf(f, it);
            case CallbackCall it -> callbackCall(f, it);
            case ComponentMethodCall it -> methodCall(f, it);
            case FunctionCall it -> functionCall(f, it);
            case CallbackReference it -> new CallbackReference(f.apply(it.callback()), it.method(), it.position());
            case LocalDeclaration it -> local(f, it);
            case IfStatement it -> ifStatement(f, it);
            case TryStatement it -> tryStatement(f, it);
            case ReturnStatement it -> returnStatement(f, it);
            case ServerRun it -> serverRun(f, it);
            case LiteralExpression ignored -> node;
            case VariableExpression ignored -> node;
            case EnumConstantExpression ignored -> node;
            case SharedConstant ignored -> node;
            case SlotExpression ignored -> node;
            case StatusExpression ignored -> node;
            case QueryExpression ignored -> node;
            case WidgetRead ignored -> node;
            case ErrorExpression ignored -> node;
        };
    }

    private static ServerRun serverRun(Function<Expression, Expression> f, ServerRun run) {
        var arguments = run.arguments().stream()
                .map(argument -> new RunArgument(argument.key(), f.apply(argument.value())))
                .toList();
        var writes = run.writes().stream()
                .map(write -> new RunWrite(write.key(), (VariableExpression) f.apply(write.target())))
                .toList();

        return new ServerRun(run.owner(), run.action(), run.request(), run.index(), arguments, writes, run.value(), run.position());
    }

    private static ReturnStatement returnStatement(Function<Expression, Expression> f, ReturnStatement returnStatement) {
        return new ReturnStatement(orNull(returnStatement.value(), f), returnStatement.position());
    }

    private static LocalDeclaration local(Function<Expression, Expression> f, LocalDeclaration it) {
        return new LocalDeclaration(
                (VariableExpression) f.apply(it.variable()), orNull(it.value(), f), it.position());
    }

    private static IfStatement ifStatement(Function<Expression, Expression> f, IfStatement it) {
        return new IfStatement(f.apply(it.condition()), f.apply(it.then()), orNull(it.otherwise(), f), it.position());
    }

    private static TryStatement tryStatement(Function<Expression, Expression> f, TryStatement it) {
        var catches = it.catches().stream()
                .map(clause -> new CatchClause(
                        clause.types(), (VariableExpression) f.apply(clause.variable()),
                        (BlockExpression) f.apply(clause.body()), clause.position()))
                .toList();

        return new TryStatement(
                (BlockExpression) f.apply(it.body()), catches,
                (BlockExpression) orNull(it.finallyBlock(), f), it.position());
    }

    private static Expression orNull(Expression node, Function<Expression, Expression> f) {
        return node == null ? null : f.apply(node);
    }

    private static Expression listValue(Function<Expression, Expression> f, ListValue listValue) {
        return new ListValue(listValue.items().stream().map(f).toList(), listValue.position());
    }

    private static StandardCall standardCall(Function<Expression, Expression> f, StandardCall call) {
        return new StandardCall(call.function(), call.arguments().stream().map(f).toList(), call.position());
    }

    private static IsomorphicCall isomorphicCall(Function<Expression, Expression> f, IsomorphicCall call) {
        return new IsomorphicCall(
                call.function(), call.owner(), call.method(), all(call.arguments(), Expression.class, f), call.position());
    }

    private static WidgetCall widgetCall(Function<Expression, Expression> f, WidgetCall call) {
        return new WidgetCall(f.apply(call.widget()), call.method(), all(call.arguments(), Expression.class, f), call.position());
    }

    private static Expression callbackCall(Function<Expression, Expression> f, CallbackCall call) {
        return new CallbackCall(f.apply(call.callback()), all(call.arguments(), Expression.class, f), call.position());
    }

    private static FunctionCall functionCall(Function<Expression, Expression> f, FunctionCall call) {
        return new FunctionCall(
                call.owner(), call.name(), call.isStatic(), call.function(), all(call.arguments(), Expression.class, f), call.position());
    }

    private static FunctionBody functionBody(Function<Expression, Expression> f, FunctionBody function) {
        return new FunctionBody(
                all(function.parameters(), VariableExpression.class, f), (BlockExpression) f.apply(function.body()), function.position());
    }

    private static ComponentMethodCall methodCall(Function<Expression, Expression> f, ComponentMethodCall call) {
        return new ComponentMethodCall(
                call.name(), functionBody(f, call.method()), all(call.arguments(), Expression.class, f), call.position());
    }

    private static ListAdd listAdd(Function<Expression, Expression> f, ListAdd listAdd) {
        return new ListAdd(f.apply(listAdd.list()), f.apply(listAdd.value()), listAdd.end(), listAdd.position());
    }

    private static RecordValue recordValue(Function<Expression, Expression> f, RecordValue recordValue) {
        return new RecordValue(recordValue.type(), values(recordValue.fields(), f), recordValue.position());
    }

    private static ListSize listSize(Function<Expression, Expression> f, ListSize listSize) {
        return new ListSize(f.apply(listSize.list()), listSize.position());
    }

    private static ListSnapshot listSnapshot(Function<Expression, Expression> f, ListSnapshot snapshot) {
        return new ListSnapshot(f.apply(snapshot.list()), snapshot.position());
    }

    private static ListQuery listQuery(Function<Expression, Expression> f, ListQuery listQuery) {
        return new ListQuery(f.apply(listQuery.root()), listQuery.stages().stream().map(stage -> stage(f, stage)).toList(), listQuery.position());
    }

    private static ListRemoveIf listRemoveIf(Function<Expression, Expression> f, ListRemoveIf it) {
        return stage(f, it.where()) instanceof ListStage.Where where
                ? new ListRemoveIf(f.apply(it.list()), where, it.position())
                : it;
    }

    private static ListSum listSum(Function<Expression, Expression> f, ListSum it) {
        return f.apply(it.item()) instanceof VariableExpression item
                ? new ListSum(f.apply(it.list()), item, f.apply(it.value()), it.type(), it.position())
                : it;
    }

    private static ListStage stage(Function<Expression, Expression> f, ListStage stage) {

        if (stage instanceof ListStage.Where(VariableExpression item, Expression predicate)) {
            var mapped = f.apply(item);
            if (mapped instanceof VariableExpression where) {
                return new ListStage.Where(where, f.apply(predicate));
            }
        }

        return stage;
    }

    private static RefRead refRead(Function<Expression, Expression> f, RefRead refRead) {
        return new RefRead(f.apply(refRead.ref()), refRead.facet(), refRead.position());
    }

    private static ItemPlace itemPlace(Function<Expression, Expression> f, ItemPlace place) {
        return new ItemPlace(f.apply(place.ref()), place.path(), place.position());
    }

    private static RefAction refAction(Function<Expression, Expression> f, RefAction it) {
        return new RefAction(
                f.apply(it.ref()), it.kind(), values(it.changes(), f),
                it.value() == null ? null : f.apply(it.value()), it.position()
        );
    }

    private static RecordPatch recordPatch(Function<Expression, Expression> f, RecordPatch it) {
        return new RecordPatch(f.apply(it.base()), values(it.changes(), f), it.position());
    }

    private static EachNode each(Function<Expression, Expression> f, EachNode node) {

        return new EachNode(
                f.apply(node.source()),  (VariableExpression) f.apply(node.item()),
                node.itemType(), f.apply(node.body()), node.key(),
                node.position()
        );
    }

    private static LetExpression let(Function<Expression, Expression> f, LetExpression let) {
        var bindings = let.bindings().stream()
                .map(it -> new LocalBinding(it.name(), it.type(), it.valueType(), f.apply(it.value()), it.position()))
                .toList();

        return new LetExpression(bindings, f.apply(let.body()), let.position());
    }

    private static JavaDouble javaDouble(Function<Expression, Expression> f, JavaDouble it) {
        return new JavaDouble(f.apply(it.value()));
    }

    private static BinaryExpression binary(Function<Expression, Expression> f, BinaryExpression it) {
        return new BinaryExpression(f.apply(it.left()), it.kind(), f.apply(it.right()), it.position());
    }

    private static TruncatingDivide truncatingDivide(Function<Expression, Expression> f, TruncatingDivide it) {
        return new TruncatingDivide(f.apply(it.left()), f.apply(it.right()), it.position());
    }

    private static IntegralRemainder integralRemainder(Function<Expression, Expression> f, IntegralRemainder it) {
        return new IntegralRemainder(f.apply(it.left()), f.apply(it.right()), it.position());
    }

    private static AssignmentExpression assignment(Function<Expression, Expression> f, AssignmentExpression it) {
        return new AssignmentExpression(f.apply(it.over()), f.apply(it.expression()), it.position());
    }

    private static ConditionExpression condition(Function<Expression, Expression> f, ConditionExpression it) {
        return new ConditionExpression(
                f.apply(it.condition()), f.apply(it.left()), f.apply(it.right()), it.position());
    }

    private static ParenthesisExpression parenthesis(Function<Expression, Expression> f, ParenthesisExpression it) {
        return new ParenthesisExpression(f.apply(it.expression()));
    }

    private static UnaryExpression unary(Function<Expression, Expression> f, UnaryExpression it) {
        return new UnaryExpression(it.operator(), f.apply(it.operand()), it.position());
    }

    private static MemberExpression member(Function<Expression, Expression> f, MemberExpression it) {
        return new MemberExpression(it.member(), f.apply(it.of()), it.position());
    }

    private static Attribute attribute(Function<Expression, Expression> f, Attribute it) {
        return new Attribute(it.htmlName(), it.jsName(), f.apply(it.value()), it.kind(), it.position());
    }

    private static EventAttribute eventAttribute(Function<Expression, Expression> f, EventAttribute it) {
        return new EventAttribute(it.htmlName(), it.jsName(), it.delegated(), f.apply(it.handler()), it.position());
    }

    private static StyleVariable styleVariable(Function<Expression, Expression> f, StyleVariable it) {
        return new StyleVariable(it.name(), f.apply(it.value()));
    }

    private static TextNode text(Function<Expression, Expression> f, TextNode it) {
        return new TextNode(f.apply(it.value()), it.position());
    }

    private static ComponentReference reference(Function<Expression, Expression> f, ComponentReference reference) {
        var arguments = reference.arguments().stream()
                .map(it -> new Argument(it.type(), it.valueType(), f.apply(it.value()), it.targets()))
                .toList();

        return new ComponentReference(reference.qualifiedName(), arguments, reference.position());
    }

    private static BlockExpression block(Function<Expression, Expression> f, BlockExpression it) {
        return new BlockExpression(all(it.statements(), Expression.class, f), it.position());
    }

    private static HandlerExpression handler(Function<Expression, Expression> f, HandlerExpression it) {
        return new HandlerExpression(it.name(), it.type(),
                all(it.parameters(), VariableExpression.class, f), f.apply(it.body()), it.position());
    }

    private static HeadNode head(Function<Expression, Expression> f, HeadNode it) {
        return new HeadNode(all(it.children(), Expression.class, f), it.position());
    }

    private static ElementNode elementNode(Function<Expression, Expression> f, ElementNode it) {
        return new ElementNode(it.tag(), it.kind(),
                all(it.attributes(), Attribute.class, f),
                all(it.events(), EventAttribute.class, f),
                all(it.styles(), StyleVariable.class, f),
                (WidgetMount) orNull(it.mount(), f),
                all(it.children(), Expression.class, f),
                it.position());
    }

    private static List<FieldValue> values(List<FieldValue> fields, Function<Expression, Expression> f) {
        return fields.stream().map(it -> new FieldValue(it.field(), f.apply(it.value()))).toList();
    }

    private static <T extends Expression> List<T> all(List<T> nodes, Class<T> kind, Function<Expression, Expression> f) {
        return nodes.stream().map(it -> kind.cast(f.apply(it))).toList();
    }
}
