package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.RefActionKind;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class RefActionLoweringTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.action.*;
            import ua.danyazero.obsession.api.list.*;
            record TaskData(int id, String data) { }
            class T {
                interface Attrs { Attrs onClick(BrowserHandler handler); }
                static Attrs attrs() { return null; }

                Ref<TaskData> task;
                TaskData other;
                String draft;
                T(Ref<TaskData> task) { this.task = task; }
                void drop() { task.remove(); }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void set_becomesAPatchOfTheNamedField() throws Exception {
        var action = actionOf("() -> task.set(TaskData::data, draft)");

        assertEquals(RefActionKind.PATCH, action.kind());
        assertEquals(1, action.changes().size());
        assertEquals("data", action.changes().getFirst().field());
        assertEquals("draft", assertInstanceOf(VariableExpression.class, action.changes().getFirst().value()).name());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void set_takesTheFieldWrittenAsALambda() throws Exception {
        var action = actionOf("() -> task.set(t -> t.data(), draft)");

        assertEquals("data", action.changes().stream().map(FieldValue::field).findFirst().orElseThrow());
    }

    @Test
    void update_becomesAReplaceWithTheValue() throws Exception {
        var action = actionOf("() -> task.update(other)");

        assertEquals(RefActionKind.REPLACE, action.kind());
        assertEquals("other", assertInstanceOf(VariableExpression.class, action.value()).name());
    }

    @Test
    void remove_becomesARemoveOfTheRef() throws Exception {
        var action = actionOf("() -> this.task.remove()");
        var ref = assertInstanceOf(VariableExpression.class, action.ref());

        assertEquals(RefActionKind.REMOVE, action.kind());
        assertEquals("task", ref.name());
        assertEquals(VariableKind.REACTIVE_PROP, ref.kind());
    }

    @Test
    void actionInAMethodOfTheComponent_isLoweredThroughItsReference() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("this::drop", true));
        var body = assertInstanceOf(BlockExpression.class, handler.body());

        assertEquals(RefActionKind.REMOVE, assertInstanceOf(RefAction.class, body.statements().getFirst()).kind());
    }

    @Test
    void fieldThatIsNotAnAccessorOfTheRecord_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> task.set(t -> t.data().trim(), draft)", true).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_REF_FIELD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void actionInAStaticComponent_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> task.remove()", false).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_REF_ACTION_STATIC), any(Object[].class));
    }

    @Test
    void actionOutsideAHandler_isReported() throws Exception {
        stubErrors();
        var fx = JavacFixture.compile(HEADER + "    void x() { task.remove(); }\n}\n");
        var scope = reactive(fx.scopeOfCall("remove"));

        assertSame(Expression.ERROR, values(fx).lower(scope.path().getLeaf(), scope));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_REF_ACTION_OUTSIDE_HANDLER), any(Object[].class));
    }

    private RefAction actionOf(String handler) throws Exception {
        return assertInstanceOf(RefAction.class, assertInstanceOf(HandlerExpression.class, lower(handler, true)).body());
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
