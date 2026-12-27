package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.StatusFacet;
import ua.danyazero.obsession.blueprint.StatusOwner;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class StatusLoweringTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.action.*;
            import static ua.danyazero.obsession.api.action.HandlerStatus.*;
            class T {
                interface Repo { void save(String text); }
                interface Attrs { Attrs onClick(BrowserHandler handler); <A> Attrs onSubmit(ServerHandler<A> handler); }
                static class LimitException extends RuntimeException { }
                static class InvalidException extends RuntimeException implements ErrorDetails<java.util.List<String>> {
                    public java.util.List<String> details() { return null; }
                }
                static Attrs attrs() { return null; }

                String draft;
                Class<LimitException> limit = LimitException.class;
                Object submit = attrs().onSubmit(this::save);
                Object click = attrs().onClick(this::reset);
                Object idle = attrs().onSubmit(this::keep);
                java.util.function.Consumer<Repo> plain = this::other;
                void save(Repo repo) { repo.save(draft); }
                void reset() { draft = ""; }
                void keep(Repo repo) { draft = ""; }
                void other(Repo repo) { repo.save(draft); }
                void never(Repo repo) { repo.save(draft); }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void readsOfAServerHandler_areStatusReads_withTheNameOfTheMethod() throws Exception {
        assertEquals(StatusFacet.PENDING, read("isPending(this::save)").facet());
        assertEquals(StatusFacet.ERROR, read("errorOf(this::save)").facet());
        assertEquals(StatusFacet.FAILED, read("isFailed(this::save)").facet());
        assertEquals(StatusOwner.handler("save"), read("isPending(this::save)").owner());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void failedWithAndDetailsOf_takeTheBinaryNameOfTheClass_andDetailsOfTakesThePrintedTypeOfTheDetails() throws Exception {
        var failed = assertInstanceOf(FailedWith.class, lower("failedWith(this::save, LimitException.class)"));
        var details = assertInstanceOf(DetailsOf.class, lower("detailsOf(this::save, InvalidException.class)"));

        assertEquals(new FailedWith(StatusOwner.handler("save"), "T$LimitException", failed.position()), failed);
        assertEquals(new DetailsOf(StatusOwner.handler("save"), "T$InvalidException", TypeRef.declared("java.util", "List", TypeRef.declared("java.lang", "String")), details.position()), details);
        verifyNoInteractions(diagnostics);
    }

    @Test
    void clearError_isAnActionOnTheStatus() throws Exception {
        var clear = assertInstanceOf(ClearError.class, lower("clearError(this::save)"));

        assertEquals(StatusOwner.handler("save"), clear.owner());
    }

    @Test
    void lambda_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("isPending(() -> { })").isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_STATUS_NOT_A_METHOD), any(Object[].class));
    }

    @Test
    void methodThatTheComponentDoesNotPassAsAHandler_isReported_alsoWhenAStatusFunctionReadsIt() throws Exception {
        stubErrors();

        assertTrue(lower("isPending(this::other)").isError());
        assertTrue(lower("isPending(this::never)").isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_STATUS_NOT_A_HANDLER), eq("other"));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_STATUS_NOT_A_HANDLER), eq("never"));
    }

    @Test
    void browserHandler_andServerHandlerThatUsesNoDependency_areAnError_andStayStatusReads() throws Exception {
        assertEquals(StatusOwner.handler("reset"), read("isPending(this::reset)").owner());
        assertEquals(StatusOwner.handler("keep"), read("isPending(this::keep)").owner());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_STATUS_WITHOUT_RUN), eq("reset"));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_STATUS_WITHOUT_RUN), eq("keep"));
        verify(diagnostics, never()).warning(any(), any(), any(Object[].class));
    }

    @Test
    void typeThatIsNotAClassLiteral_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("failedWith(this::save, limit)").isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_STATUS_TYPE_NOT_LITERAL), any(Object[].class));
    }

    private StatusRead read(String expression) throws Exception {
        return assertInstanceOf(StatusRead.class, lower(expression));
    }

    private Expression lower(String expression) throws Exception {
        var fx = JavacFixture.compile(HEADER + "    Object x = " + expression + ";\n}\n");
        var initializer = fx.scopeOfInitializer("x").path();
        var scope = new Scope(new Owner("T", true), initializer.getParentPath());
        var literals = new LiteralLowering(fx.javac, diagnostics);
        var values = new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics), literals, diagnostics);

        return values.lower(initializer.getLeaf(), scope);
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
