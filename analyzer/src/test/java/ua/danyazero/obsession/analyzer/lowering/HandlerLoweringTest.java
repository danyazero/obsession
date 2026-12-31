package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.RunArgument;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart;
import ua.danyazero.obsession.blueprint.RunWrite;
import ua.danyazero.obsession.blueprint.expression.ArithmeticResult;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.ListAdd;
import ua.danyazero.obsession.blueprint.expression.CallbackCall;
import ua.danyazero.obsession.blueprint.expression.IfStatement;
import ua.danyazero.obsession.blueprint.expression.ServerRun;
import ua.danyazero.obsession.blueprint.expression.TryStatement;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.LocalDeclaration;
import ua.danyazero.obsession.blueprint.expression.UnaryExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class HandlerLoweringTest {
    private static final String PRELUDE = """
            import ua.danyazero.obsession.api.Event;
            import ua.danyazero.obsession.api.Load;
            import ua.danyazero.obsession.api.action.*;
            import ua.danyazero.obsession.api.dom.HTMLElement;
            import ua.danyazero.obsession.api.dom.HTMLInputElement;
            import ua.danyazero.obsession.api.dom.HTMLButtonElement;

            class T {
                interface Attrs {
                    Attrs onClick(BrowserHandler handler);
                    Attrs onKey(BrowserEventHandler<HTMLElement> handler);
                    <A> Attrs onKey(UnaryHandler<A> handler);
                    Attrs onInput(BrowserEventHandler<HTMLInputElement> handler);
                    <A> Attrs onInput(UnaryHandler<A> handler);
                    <A> Attrs onServer(ServerHandler<A> handler);
                    <A> Attrs onServerInput(ServerEventHandler<HTMLInputElement, A> handler);
                    Attrs onValue(java.util.function.Consumer<String> handler);
                    Attrs plain(String value);
                }

                static Attrs attrs() { return null; }

                int count;
                int other;
            """;

    private static final String SERVER = """
                interface Repo { void save(int value); void log(Object value); int count(); int next(); }
                java.util.function.Consumer<Integer> created;
                T(java.util.function.Consumer<Integer> created) { this.created = created; }
                @ua.danyazero.obsession.api.State int total;
                @ua.danyazero.obsession.api.State ua.danyazero.obsession.api.list.ReactiveList<Integer> numbers;
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);
    private Owner owner;

    @Test
    void lambda_withoutEvent_hasNoParameters_andNoName() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("() -> count++"));

        assertNull(handler.name());
        assertTrue(handler.parameters().isEmpty());
        assertInstanceOf(UnaryExpression.class, assertInstanceOf(ArithmeticResult.class, handler.body()).value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambda_withEvent_keepsEventParameter() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onKey", "e -> count++"));

        assertEquals(1, handler.parameters().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambda_ofAFunctionThatIsNotAServerHandler_keepsItsParameter_asALocalValue() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onValue", "text -> count++"));

        assertEquals(List.of(VariableKind.LOCAL), handler.parameters().stream().map(VariableExpression::kind).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambdaParameter_withTheNameOfAField_isReported() throws Exception {
        stubErrors();

        var result = lower("onValue", "other -> count++");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_LOCAL_FIELD_NAME), eq("other"));
    }

    @Test
    void memberReference_localsOfTheMethod_areDeclaredAndRead() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class,
                lower("onClick", "this::add", "void add() { int step = 2; count += step; }"));

        var block = assertInstanceOf(BlockExpression.class, handler.body());
        assertInstanceOf(LocalDeclaration.class, block.statements().getFirst());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void memberReference_parameterKind_matchesLambdaParameterKind() throws Exception {
        var lambda = assertInstanceOf(HandlerExpression.class, lower("onKey", "e -> count++"));
        var reference = assertInstanceOf(HandlerExpression.class,
                lower("onKey", "this::type", "void type(Event<HTMLElement> e) { count++; }"));

        assertEquals(lambda.parameters().getFirst().kind(), reference.parameters().getFirst().kind());
    }

    @Test
    void lambda_blockBody_lowersEveryStatement() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("() -> { count++; other = 1; }"));

        var block = assertInstanceOf(BlockExpression.class, handler.body());
        assertEquals(2, block.statements().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambda_unsupportedStatement_isReported_andHandlerIsError() throws Exception {
        stubErrors();

        var result = lower("() -> { while (count > 0) { } }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void lambda_oneBadStatementAmongGood_failsWholeHandler() throws Exception {
        stubErrors();

        var result = lower("() -> { count++; while (count > 0) { } }");

        assertTrue(result.isError());
    }

    @Test
    void lambda_expressionBodyThatFails_isError() throws Exception {
        stubErrors();

        var result = lower("() -> java.util.Objects.hash(count)");

        assertTrue(result.isError());
    }

    @Test
    void notAFunctionalParameter_fallsBackToValueLowering() throws Exception {
        stubErrors();

        var result = lower("plain", "\"text\"");

        assertFalse(result.isError());
        assertFalse(result instanceof HandlerExpression);
    }

    @Test
    void ternaryOfAnEvent_isAChoiceOfHandlers_alsoInParentheses() throws Exception {
        var choice = assertInstanceOf(ConditionExpression.class,
                lower("onClick", "(count > 0 ? this::inc : (count < 0 ? () -> count++ : null))", "void inc() { count++; }"));

        assertEquals("inc", assertInstanceOf(HandlerExpression.class, choice.left()).name());
        var nested = assertInstanceOf(ConditionExpression.class, choice.right());
        assertInstanceOf(HandlerExpression.class, nested.left());
        assertTrue(LiteralExpression.isNull(nested.right()));
    }

    @Test
    void memberReference_isInlined_withMethodParameters_andTheNameOfTheMethod() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onClick", "this::inc", "void inc() { count++; }"));

        assertEquals("inc", handler.name());
        assertTrue(handler.parameters().isEmpty());
        var block = assertInstanceOf(BlockExpression.class, handler.body());
        assertEquals(1, block.statements().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void memberReference_toForeignMethod_isReported() throws Exception {
        stubErrors();

        var result = lower("onClick", "System.out::println", "");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_REFERENCE_FOREIGN), any(Object[].class));
    }

    @Test
    void memberReference_toNonVoidMethod_isReported() throws Exception {
        stubErrors();

        var result = lower("onClick", "this::get", "int get() { return 1; }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_METHOD_NOT_VOID), any(Object[].class));
    }

    @Test
    void memberReference_toLoader_isReported() throws Exception {
        stubErrors();

        var result = lower("onClick", "this::fetch", "@Load void fetch() { count++; }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_METHOD_IS_LOADER), any(Object[].class));
    }

    @Test
    void memberReference_toOverloadedMethod_isReported() throws Exception {
        stubErrors();

        var result = lower("onClick", "this::inc", "void inc() { count++; } void inc(int by) { count += by; }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_METHOD_OVERLOADED), any(Object[].class));
    }

    @Test
    void serverLambda_losesItsDependency_andItsStatementIsARun() throws Exception {
        var source = "(Repo repo) -> repo.save(total)";
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", source, SERVER));

        assertTrue(handler.parameters().isEmpty());
        var run = assertInstanceOf(ServerRun.class, handler.body());
        assertEquals("T", run.owner());
        assertTrue(run.action().matches("lambda\\$[a-z][a-z2-7]{5}"), run.action());
        assertEquals(owner.actions().getFirst().name(), run.action());
        assertEquals(0, run.index());
        assertEquals(List.of(new RunArgument("total", new VariableExpression("total", VariableKind.STATE, run.arguments().getFirst().value().position()))),
                run.arguments());
        assertTrue(run.writes().isEmpty());
        assertFalse(run.value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambdaWhoseParameterIsNotTheEvent_isAServerHandler() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onKey", "(Repo repo) -> repo.save(1)", SERVER));

        assertTrue(handler.parameters().isEmpty());
        assertInstanceOf(ServerRun.class, handler.body());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void referenceToAServerMethod_keepsItsName_andWritesTheDeclaredLocalAndTheState() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onKey", "this::save",
                SERVER + "void save(Repo repo) { int next = repo.next(); total = repo.count(); total += next; total += repo.next(); }"));

        assertEquals("save", handler.name());
        assertTrue(handler.parameters().isEmpty());
        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        var declaration = assertInstanceOf(ServerRun.class, statements.get(0));
        assertTrue(declaration.action().matches("save\\$[a-z][a-z2-7]{5}"), declaration.action());
        assertEquals(List.of("next"), declaration.writes().stream().map(RunWrite::key).toList());
        assertEquals(VariableKind.LOCAL, declaration.writes().getFirst().target().kind());
        var assignment = assertInstanceOf(ServerRun.class, statements.get(1));
        assertEquals(List.of(), assignment.arguments());
        assertEquals(VariableKind.STATE, assignment.writes().getFirst().target().kind());
        assertInstanceOf(AssignmentExpression.class, statements.get(2));
        var compound = assertInstanceOf(ServerRun.class, statements.get(3));
        assertEquals(List.of("total"), compound.arguments().stream().map(RunArgument::key).toList());
        assertEquals(List.of("total"), compound.writes().stream().map(RunWrite::key).toList());
        assertEquals(3, owner.actions().size());
        for (var run : List.of(declaration, assignment, compound)) {
            var action = owner.actions().stream().filter(it -> it.name().equals(run.action())).findFirst().orElseThrow();
            assertEquals(action.arguments().stream().map(ActionVariable::key).toList(), run.arguments().stream().map(RunArgument::key).toList());
            assertEquals(List.of(((ActionResult.Written) action.result()).key()), run.writes().stream().map(RunWrite::key).toList());
        }
        assertEquals(List.of(declaration.request(), 1), List.of(assignment.request(), assignment.index()));
        assertEquals(0, declaration.index());
        assertNotEquals(declaration.request(), compound.request());
        assertEquals(0, compound.index());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void runsInTryAndIf_areDividedByTheSameRules() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer",
                "(Repo repo) -> { try { repo.save(total); } catch (RuntimeException e) { total = 0; } if (total > 0) { repo.save(2); } }", SERVER));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        var attempt = assertInstanceOf(TryStatement.class, statements.get(0));
        assertInstanceOf(ServerRun.class, attempt.body().statements().getFirst());
        var condition = assertInstanceOf(IfStatement.class, statements.get(1));
        assertInstanceOf(ServerRun.class, assertInstanceOf(BlockExpression.class, condition.then()).statements().getFirst());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void sameStatementTwice_isOneAction_inOneRequest() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", "(Repo repo) -> { repo.save(total); repo.save(total); }", SERVER));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        var first = assertInstanceOf(ServerRun.class, statements.get(0));
        var second = assertInstanceOf(ServerRun.class, statements.get(1));
        assertEquals(first.action(), second.action());
        assertEquals(List.of(first.request(), 0), List.of(second.request(), first.index()));
        assertEquals(1, second.index());
        assertEquals(1, owner.actions().size());
    }

    @Test
    void conditionThatUsesADependency_isARunWithAValue_thatJoinsTheRunBefore() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class,
                lower("onServer", "(Repo repo) -> { repo.save(1); if (repo.count() > 0) total = 1; repo.save(2); }", SERVER));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        var save = assertInstanceOf(ServerRun.class, statements.get(0));
        var condition = assertInstanceOf(ServerRun.class, assertInstanceOf(IfStatement.class, statements.get(1)).condition());
        var after = assertInstanceOf(ServerRun.class, statements.get(2));
        assertTrue(condition.value());
        assertEquals(List.of(save.request(), 1), List.of(condition.request(), condition.index()));
        assertNotEquals(save.request(), after.request());
        var action = owner.actions().stream().filter(it -> it.name().equals(condition.action())).findFirst().orElseThrow();
        assertEquals(ActionResult.VALUE, action.result());
        assertEquals(new TypeRef.Primitive(PrimitiveKind.BOOLEAN), action.valueType());
        assertEquals(List.of(new CodePart.Variable("repo"), new CodePart.Text(".count() > 0")), action.code());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void listAdditionOfAServerValue_staysInTheBrowser() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class,
                lower("onServer", "(Repo repo) -> numbers.add(repo.next() + total)", SERVER));

        var add = assertInstanceOf(ListAdd.class, handler.body());
        var run = assertInstanceOf(ServerRun.class, add.value());
        assertTrue(run.value());
        assertEquals(List.of("total"), run.arguments().stream().map(RunArgument::key).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void runThatWritesABoundField_writesThePlace_asForState() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", "(Repo repo) -> value = repo.count()",
                SERVER + "@ua.danyazero.obsession.api.Bound int value;"));

        var run = assertInstanceOf(ServerRun.class, handler.body());
        assertEquals(List.of("value"), run.writes().stream().map(RunWrite::key).toList());
        assertEquals(VariableKind.BOUND, run.writes().getFirst().target().kind());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void runThatWritesAFieldWithoutState_isReported() throws Exception {
        stubErrors();

        var result = lower("onServer", "(Repo repo) -> count = repo.count()", SERVER);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_RUN_WRITE_TARGET), any(Object[].class));
    }

    @Test
    void handlerOfTheEventOfAnotherElement_isNotAServerHandler() throws Exception {
        stubErrors();

        var lambda = lower("onInput", "(Event<HTMLButtonElement> e) -> count++");
        var reference = lower("onInput", "this::type", "void type(Event<HTMLButtonElement> e) { count++; }");

        assertTrue(lambda.isError());
        assertTrue(reference.isError());
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.STMT_HANDLER_EVENT_OF_ANOTHER_ELEMENT), any(Object[].class));
        verify(diagnostics, never()).error(any(), eq(ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void helperThatGetsADependency_hasItAsADependency_andLosesTheArgument() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", "(Repo repo) -> create(repo, 2)",
                SERVER + "void create(Repo repository, int value) { total = value; repository.save(total); }"));

        var call = assertInstanceOf(CallbackCall.class, handler.body());
        assertEquals(List.of("2"), call.arguments().stream().map(it -> String.valueOf(((LiteralExpression) it).value())).toList());
        var helper = assertInstanceOf(HandlerExpression.class, call.callback());
        assertEquals(List.of("value"), helper.parameters().stream().map(VariableExpression::name).toList());
        var statements = assertInstanceOf(BlockExpression.class, helper.body()).statements();
        assertInstanceOf(AssignmentExpression.class, statements.get(0));
        var run = assertInstanceOf(ServerRun.class, statements.get(1));
        assertTrue(run.action().matches("create\\$[a-z][a-z2-7]{5}"), run.action());
        assertEquals(List.of(new ActionVariable("repository", TypeRef.declared("", "T.Repo"))), owner.actions().getFirst().dependencies());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void helperCalledTwice_isTheSameRunTwice_andOneAction() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", "(Repo repo) -> { create(repo); create(repo); }",
                SERVER + "void create(Repo repository) { repository.save(total); }"));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        assertEquals(runOf(statements.get(0)), runOf(statements.get(1)));
        assertEquals(1, owner.actions().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void helperThatPassesItsDependencyOn_givesItToTheNextHelper() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", "(Repo repo) -> create(repo)",
                SERVER + "void create(Repo repository) { keep(repository); } void keep(Repo store) { store.save(total); }"));

        var create = assertInstanceOf(HandlerExpression.class, assertInstanceOf(CallbackCall.class, handler.body()).callback());
        var keep = assertInstanceOf(CallbackCall.class, assertInstanceOf(BlockExpression.class, create.body()).statements().getFirst());
        assertTrue(runOf(keep).action().startsWith("keep$"), runOf(keep).action());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void helperArgumentThatUsesADependency_isARunWithAValue() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class,
                lower("onServer", "(Repo repo) -> create(repo.count())", SERVER + "void create(int value) { total = value; }"));

        var call = assertInstanceOf(CallbackCall.class, handler.body());
        var run = assertInstanceOf(ServerRun.class, call.arguments().getFirst());
        assertTrue(run.value());
        assertEquals(new TypeRef.Primitive(PrimitiveKind.INT), owner.actions().getFirst().valueType());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void declaredLocalThatNoLaterCodeUses_isARunWithoutAValue() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", "(Repo repo) -> { int next = repo.next(); total = 1; }", SERVER));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        var run = assertInstanceOf(ServerRun.class, statements.getFirst());
        assertTrue(run.writes().isEmpty());
        var action = owner.actions().getFirst();
        assertEquals(ActionResult.NONE, action.result());
        assertNull(action.valueType());
        assertEquals(List.of(new CodePart.Variable("repo"), new CodePart.Text(".next()")), action.code());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void declaredLocalThatLaterCodeAssigns_comesBack_becauseTheBrowserDeclaresIt() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", "(Repo repo) -> { int next = repo.next(); next = 1; }", SERVER));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        assertEquals(List.of("next"), assertInstanceOf(ServerRun.class, statements.getFirst()).writes().stream().map(RunWrite::key).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void declaredLocalThatALaterRunReads_comesBack() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer", "(Repo repo) -> { int next = repo.next(); repo.save(next); }", SERVER));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        var declaration = assertInstanceOf(ServerRun.class, statements.get(0));
        assertEquals(List.of("next"), declaration.writes().stream().map(RunWrite::key).toList());
        var save = assertInstanceOf(ServerRun.class, statements.get(1));
        assertEquals(List.of("next"), save.arguments().stream().map(RunArgument::key).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void runThatReadsAValueWrittenAfterTheRunBefore_isANewRequest() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer",
                "(Repo repo) -> { repo.save(total); total = 1; repo.save(total); repo.save(2); }", SERVER));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        var first = assertInstanceOf(ServerRun.class, statements.get(0));
        var second = assertInstanceOf(ServerRun.class, statements.get(2));
        var third = assertInstanceOf(ServerRun.class, statements.get(3));
        assertNotEquals(first.request(), second.request());
        assertEquals(List.of(second.request(), 1), List.of(third.request(), third.index()));
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ifStopsTheJoin_andItsBranchHasItsOwnRequests() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer",
                "(Repo repo) -> { repo.save(1); if (total > 0) { repo.save(2); } repo.save(3); }", SERVER));

        var statements = assertInstanceOf(BlockExpression.class, handler.body()).statements();
        var before = assertInstanceOf(ServerRun.class, statements.get(0));
        var condition = assertInstanceOf(IfStatement.class, statements.get(1));
        var inside = assertInstanceOf(ServerRun.class, assertInstanceOf(BlockExpression.class, condition.then()).statements().getFirst());
        var after = assertInstanceOf(ServerRun.class, statements.get(2));
        assertEquals(3, java.util.Set.of(before.request(), inside.request(), after.request()).size());
        assertEquals(List.of(0, 0, 0), List.of(before.index(), inside.index(), after.index()));
        verifyNoInteractions(diagnostics);
    }

    @Test
    void runOfAFinallyBlock_joinsTheTryBlock_andACatchClauseHasItsOwnRequest() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onServer",
                "(Repo repo) -> { try { repo.save(1); } catch (RuntimeException e) { repo.save(2); } finally { repo.save(3); } }", SERVER));

        var attempt = assertInstanceOf(TryStatement.class, assertInstanceOf(BlockExpression.class, handler.body()).statements().getFirst());
        var body = assertInstanceOf(ServerRun.class, attempt.body().statements().getFirst());
        var caught = assertInstanceOf(ServerRun.class, attempt.catches().getFirst().body().statements().getFirst());
        var last = assertInstanceOf(ServerRun.class, attempt.finallyBlock().statements().getFirst());
        assertEquals(List.of(body.request(), 1), List.of(last.request(), last.index()));
        assertNotEquals(body.request(), caught.request());
        assertEquals(0, caught.index());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void eventInARun_isReported() throws Exception {
        stubErrors();

        var result = lower("onServerInput", "(Event<HTMLInputElement> e, Repo repo) -> repo.log(e)", SERVER);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_RUN_EVENT), eq("e"));
    }

    @Test
    void callbackInARun_isReported() throws Exception {
        stubErrors();

        var result = lower("onServer", "(Repo repo) -> repo.log(created)", SERVER);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_RUN_CALLBACK), eq("created"));
    }

    @Test
    void fieldWithoutStateInARun_isReported() throws Exception {
        stubErrors();

        var result = lower("onServer", "(Repo repo) -> repo.save(count)", SERVER);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_RUN_FIELD), eq("count"));
    }

    @Test
    void changeOfAListInARun_isReported() throws Exception {
        stubErrors();

        var result = lower("onServer", "(Repo repo) -> repo.log(numbers.add(1))", SERVER);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_RUN_BROWSER_CHANGE), eq("numbers.add"));
    }

    @Test
    void assignmentOfAnOuterVariableInsideARun_isReported() throws Exception {
        stubErrors();

        var increment = lower("onServer", "(Repo repo) -> repo.save(total++)", SERVER);
        var assignment = lower("onServer", "(Repo repo) -> repo.save(total = 2)", SERVER);

        assertTrue(increment.isError());
        assertTrue(assignment.isError());
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.STMT_RUN_OUTER_ASSIGNMENT), eq("total"));
    }

    private static ServerRun runOf(Expression call) {
        var helper = assertInstanceOf(HandlerExpression.class, assertInstanceOf(CallbackCall.class, call).callback());

        return assertInstanceOf(ServerRun.class, assertInstanceOf(BlockExpression.class, helper.body()).statements().getFirst());
    }

    private Expression lower(String lambda) throws Exception {
        return lower("onClick", lambda, "");
    }

    private Expression lower(String attribute, String argument) throws Exception {
        return lower(attribute, argument, "");
    }

    private Expression lower(String attribute, String argument, String members) throws Exception {
        var fx = JavacFixture.compile(PRELUDE + members + "\n    Object x = attrs()." + attribute + "(" + argument + ");\n}\n");
        var initializer = fx.scopeOfInitializer("x");
        var scope = new Scope(new Owner(initializer.owner().getQualifiedName(), true), initializer.path());
        owner = scope.owner();
        var invocation = (MethodInvocationTree) scope.path().getLeaf();

        var literals = new LiteralLowering(fx.javac, diagnostics);
        var values = new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics), literals, diagnostics);
        var statements = new StatementLowering(fx.javac, values, diagnostics);
        var variables = new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics);
        var handlers = new HandlerLowering(fx.javac, values, variables, statements, diagnostics);

        return handlers.lowerEvent(invocation.getArguments().getFirst(), fx.javac.methodOf(scope).getParameters().getFirst().asType(), scope);
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
