package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.RefActionKind;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class RefActionLoweringTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.action.*;
            import ua.danyazero.obsession.api.list.*;
            record TaskData(int id, String data) { }
            class T {
                interface Attrs { Attrs onClick(BrowserHandler handler); }
                record Wide(long count, Integer boxed) { }
                record Box<V>(int id, V value) { }
                static Attrs attrs() { return null; }

                Ref<Wide> wide;
                Ref<TaskData> task;
                Ref<Box<String>> box;
                TaskData other;
                Integer boxed;
                String draft;
                Edit<TaskData> kept;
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

    @Test
    void valueOfTheTypeOfTheField_isAccepted() throws Exception {
        assertEquals(RefActionKind.PATCH, actionOf("() -> task.set(TaskData::id, 5)").kind());
        assertEquals(RefActionKind.PATCH, actionOf("() -> wide.set(Wide::count, 5)").kind());
        assertEquals(RefActionKind.PATCH, actionOf("() -> wide.set(Wide::boxed, 5)").kind());
        assertEquals(RefActionKind.PATCH, actionOf("() -> task.set(TaskData::data, null)").kind());
        assertEquals(RefActionKind.PATCH, actionOf("() -> task.set(t -> t.data(), draft + 1)").kind());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void valueOfAnotherType_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> task.set(TaskData::data, 5)", true).isError());
        assertTrue(lower("() -> task.set(t -> t.id(), draft)", true).isError());
        assertTrue(lower("() -> task.set(TaskData::id, null)", true).isError());
        assertTrue(lower("() -> task.set(TaskData::id, boxed)", true).isError());
        verify(diagnostics, times(4)).error(any(), eq(ErrorCode.VALUE_REF_FIELD_TYPE_MISMATCH), any(Object[].class));
    }

    @Test
    void fieldOfAGenericRecord_isCheckedAgainstTheTypeOfTheItem() throws Exception {
        stubErrors();

        assertEquals(RefActionKind.PATCH, actionOf("() -> box.set(Box::value, draft)").kind());
        verifyNoInteractions(diagnostics);

        assertTrue(lower("() -> box.set(Box::value, 5)", true).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_REF_FIELD_TYPE_MISMATCH), any(Object[].class));
    }

    @Test
    void mismatch_namesTheFieldAndBothTypes() throws Exception {
        stubErrors();
        lower("() -> task.set(TaskData::data, 5)", true);

        var reported = mockingDetails(diagnostics).getInvocations().iterator().next().getArguments();

        assertEquals(ErrorCode.VALUE_REF_FIELD_TYPE_MISMATCH, reported[1]);
        assertEquals(List.of("data", "java.lang.String", "int"),
                Arrays.stream(reported).skip(2).map(String::valueOf).toList());
    }

    @Test
    void savedEdit_becomesOnePatchOfAllItsChanges() throws Exception {
        var action = actionOf("() -> task.edit().with(TaskData::data, draft).with(t -> t.id(), 5).save()");

        assertEquals(RefActionKind.PATCH, action.kind());
        assertEquals("task", assertInstanceOf(VariableExpression.class, action.ref()).name());
        assertEquals(List.of("data", "id"), action.changes().stream().map(FieldValue::field).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void valueOfAnEdit_becomesAPatchOfTheValueOfTheRef() throws Exception {
        var replace = actionOf("() -> task.update(task.edit().with(TaskData::data, draft).value())");
        var patch = assertInstanceOf(RecordPatch.class, replace.value());

        assertEquals(RefFacet.VALUE, assertInstanceOf(RefRead.class, patch.base()).facet());
        assertEquals(List.of("data"), patch.changes().stream().map(FieldValue::field).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void editThatIsNotOneWholeChain_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> task.edit()", true).isError());
        assertTrue(lower("() -> task.edit().with(TaskData::data, draft)", true).isError());
        assertTrue(lower("() -> task.edit().save()", true).isError());
        assertTrue(lower("() -> kept.save()", true).isError());
        assertTrue(lower("() -> kept.with(TaskData::data, draft).save()", true).isError());
        verify(diagnostics, times(5)).error(any(), eq(ErrorCode.VALUE_REF_EDIT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void changeOfAnEdit_isCheckedLikeTheValueOfSet() throws Exception {
        stubErrors();

        assertTrue(lower("() -> task.edit().with(TaskData::data, 5).save()", true).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_REF_FIELD_TYPE_MISMATCH), any(Object[].class));
        verify(diagnostics, never()).error(any(), eq(ErrorCode.VALUE_REF_EDIT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void saveInAStaticComponent_isReported_andNamesTheComponent() throws Exception {
        stubErrors();

        assertTrue(lower("() -> task.edit().with(TaskData::data, draft).save()", false).isError());

        var reported = mockingDetails(diagnostics).getInvocations().iterator().next().getArguments();
        assertEquals(ErrorCode.VALUE_REF_ACTION_STATIC, reported[1]);
        assertEquals(List.of("save", "T"), Arrays.stream(reported).skip(2).map(String::valueOf).toList());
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
        var handlers = new HandlerLowering(fx.javac, values, variables, new StatementLowering(fx.javac, values, diagnostics), diagnostics);

        return handlers.lowerEvent(invocation.getArguments().getFirst(), fx.javac.methodOf(scope).getParameters().getFirst().asType(), scope);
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
