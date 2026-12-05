package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class ListActionLoweringTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.action.*;
            import ua.danyazero.obsession.api.list.*;
            record TaskData(int id, String data) { }
            class T {
                interface Attrs { Attrs onClick(BrowserHandler handler); }
                static Attrs attrs() { return null; }

                @State ReactiveList<TaskData> tasks;
                @State Resource<TaskData> remote;
                @State String draft;
                ReactiveList<TaskData> given;

                T(ReactiveList<TaskData> given) { this.given = given; }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void add_becomesAnActionOnTheList_withTheValueToAdd() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("() -> tasks.add(new TaskData(0, draft))", true));
        var add = assertInstanceOf(ListAdd.class, handler.body());

        assertEquals("tasks", assertInstanceOf(VariableExpression.class, add.list()).name());
        assertEquals(2, assertInstanceOf(RecordValue.class, add.value()).fields().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void addToAQuery_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> tasks.reversed().add(new TaskData(0, draft))", true).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_LIST_ACTION_SOURCE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void addToAProp_isReported_becauseOnlyTheOwnerOfTheStateCanChangeIt() throws Exception {
        stubErrors();

        assertTrue(lower("() -> given.add(new TaskData(0, draft))", true).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_LIST_ACTION_NOT_STATE), any(Object[].class));
    }

    @Test
    void addOutsideAHandler_isReported() throws Exception {
        stubErrors();
        var fx = JavacFixture.compile(HEADER + "    void x() { tasks.add(null); }\n}\n");
        var scope = reactive(fx.scopeOfCall("add"));

        assertSame(Expression.ERROR, values(fx).lower(scope.path().getLeaf(), scope));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_LIST_ACTION_OUTSIDE_HANDLER), any(Object[].class));
    }

    @Test
    void addInAStaticComponent_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> tasks.add(new TaskData(0, draft))", false).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_LIST_ACTION_STATIC), any(Object[].class));
    }

    @Test
    void reload_becomesAnActionOnTheResource() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("() -> remote.reload()", true));
        var reload = assertInstanceOf(ListReload.class, handler.body());

        assertEquals("remote", assertInstanceOf(VariableExpression.class, reload.list()).name());
        verifyNoInteractions(diagnostics);
    }

    private Expression lower(String handler, boolean reactive) throws Exception {
        var fx = JavacFixture.compile(HEADER + "    Object x = attrs().onClick(" + handler + ");\n}\n");
        var declared = fx.scopeOfInitializer("x");
        var scope = reactive ? reactive(declared) : declared;
        var invocation = assertInstanceOf(MethodInvocationTree.class, scope.path().getLeaf());

        var values = values(fx);
        var variables = new VariableLowering(fx.javac, new LiteralLowering(fx.javac, diagnostics), new Constructors(fx.javac), diagnostics);
        var handlers = new HandlerLowering(fx.javac, values, variables, new StatementLowering(values, diagnostics), diagnostics);

        return handlers.lower(invocation.getArguments().getFirst(), fx.javac.methodOf(scope), scope);
    }

    private ValueLowering values(JavacFixture fx) {
        var literals = new LiteralLowering(fx.javac, diagnostics);

        return new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics), literals, diagnostics);
    }

    private static Scope reactive(Scope scope) {
        return new Scope(new Owner("T", true), scope.path());
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
