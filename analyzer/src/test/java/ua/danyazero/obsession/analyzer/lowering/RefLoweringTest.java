package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.MemberExpression;
import ua.danyazero.obsession.blueprint.expression.RefRead;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class RefLoweringTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.list.*;
            record TaskData(int id, String data) { }
            class T {
                Ref<TaskData> task;
                TaskData plain;
                T(Ref<TaskData> task) { this.task = task; }
                Ref<TaskData> other() { return task; }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void everyRead_becomesARefReadOfItsFacet() throws Exception {
        var reads = Map.of(
                "task.get()", RefFacet.VALUE,
                "task.isPending()", RefFacet.PENDING,
                "task.error()", RefFacet.ERROR,
                "task.index()", RefFacet.INDEX,
                "task.isFirst()", RefFacet.FIRST,
                "task.isLast()", RefFacet.LAST
        );

        for (var read : reads.entrySet()) {
            var node = assertInstanceOf(RefRead.class, lower(read.getKey()), read.getKey());

            assertEquals(read.getValue(), node.facet(), read.getKey());
        }
        verifyNoInteractions(diagnostics);
    }

    @Test
    void readOfAField_readsTheProp_andDependsOnItsFacet() throws Exception {
        var node = assertInstanceOf(RefRead.class, lower("this.task.isPending()"));

        var ref = assertInstanceOf(VariableExpression.class, node.ref());
        assertEquals("task", ref.name());
        assertEquals(VariableKind.REACTIVE_PROP, ref.kind());
        assertEquals(Set.of("prop:task#pending"), node.reactiveRefs());
    }

    @Test
    void accessorOfTheValue_becomesAMemberOfTheRead() throws Exception {
        var member = assertInstanceOf(MemberExpression.class, lower("task.get().data()"));

        assertEquals("data", member.member());
        assertEquals(RefFacet.VALUE, assertInstanceOf(RefRead.class, member.of()).facet());
        assertEquals(Set.of("prop:task#value"), member.reactiveRefs());
    }

    @Test
    void accessorOfAPlainRecord_becomesAMember() throws Exception {
        var member = assertInstanceOf(MemberExpression.class, lower("plain.data()"));

        assertEquals("data", member.member());
        assertEquals("plain", assertInstanceOf(VariableExpression.class, member.of()).name());
    }

    @Test
    void refWithoutACall_isReported() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("task"));
        assertSame(Expression.ERROR, lower("this.task"));
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.VALUE_REF_BARE), any(Object[].class));
    }

    @Test
    void readOfARefThatIsNotNamed_isReported() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("other().isPending()"));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_REF_SOURCE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void callThatIsNotARead_isUnsupported() throws Exception {
        stubErrors();

        assertSame(Expression.ERROR, lower("task.edit()"));
        assertSame(Expression.ERROR, lower("plain.toString()"));
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class));
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }

    private Expression lower(String expression) throws Exception {
        var fx = JavacFixture.compile(HEADER + "    Object x = " + expression + ";\n}\n");
        var scope = fx.scopeOfInitializer("x");
        var literals = new LiteralLowering(fx.javac, diagnostics);
        var variables = new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics);

        return new ValueLowering(fx.javac, variables, literals, diagnostics).lower(scope.path().getLeaf(), scope);
    }
}
