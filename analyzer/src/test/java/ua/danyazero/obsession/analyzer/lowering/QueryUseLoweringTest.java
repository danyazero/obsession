package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.StatusFacet;
import ua.danyazero.obsession.blueprint.StatusOwner;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class QueryUseLoweringTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.query.Query;
            import static ua.danyazero.obsession.api.action.HandlerStatus.*;
            class T {
                interface Repo { String one(); }
                static class LimitException extends RuntimeException { }

                T other;
                static final Query<String> SHARED = Query.of((Repo repo) -> repo.one());
                final Query<String> found = Query.of((Repo repo) -> repo.one());
                final Query<Integer> total = Query.of((Repo repo) -> 1);
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @ParameterizedTest
    @ValueSource(strings = {"found.data()", "this.found.data()"})
    void data_isAReactiveReadOfTheQuery(String read) throws Exception {
        var data = assertInstanceOf(QueryData.class, lower(read, false));

        assertEquals("found", data.query());
        assertTrue(data.isReactive());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void dataThatIsUsedAsAValue_isCheckedForNull() throws Exception {
        var sum = assertInstanceOf(BinaryExpression.class, lower("total.data() > 1", false));

        assertInstanceOf(NonNull.class, sum.left());
    }

    @Test
    void statusFunctions_readTheStatusOfTheQuery() throws Exception {
        var pending = assertInstanceOf(StatusRead.class, lower("isPending(found)", false));
        var failed = assertInstanceOf(FailedWith.class, lower("failedWith(this.found, LimitException.class)", false));

        assertEquals(StatusOwner.query("found"), pending.owner());
        assertEquals(StatusFacet.PENDING, pending.facet());
        assertEquals(StatusOwner.query("found"), failed.owner());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void refetch_isAnActionOfAHandler_andAnErrorInAValue() throws Exception {
        stubErrors();

        assertEquals("found", assertInstanceOf(QueryRefetch.class, lower("found.refetch()", true)).query());
        verifyNoInteractions(diagnostics);

        assertTrue(lower("found.refetch()", false).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_WRITE_OUTSIDE_HANDLER), any(Object[].class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"other.found.data()", "SHARED.data()", "Query.of((Repo repo) -> repo.one()).data()", "isPending(other.found)", "isPending(SHARED)"})
    void queryThatIsNotAFieldOfThisComponent_isReported(String read) throws Exception {
        stubErrors();

        assertTrue(lower(read, false).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.QUERY_AS_VALUE), any(Object[].class));
    }

    private Expression lower(String expression, boolean inHandler) throws Exception {
        var fx = JavacFixture.compile(HEADER + "    Object x = " + expression + ";\n}\n");
        var initializer = fx.scopeOfInitializer("x").path();
        var scope = new Scope(new Owner("T", true), initializer.getParentPath());
        var literals = new LiteralLowering(fx.javac, diagnostics);
        var values = new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics), literals, diagnostics);

        return values.lower(initializer.getLeaf(), inHandler ? scope.insideHandler(Set.of()) : scope);
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
