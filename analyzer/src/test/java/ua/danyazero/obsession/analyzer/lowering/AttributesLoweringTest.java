package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AttributesLoweringTest {
    private static final String PRELUDE = """
            import ua.danyazero.obsession.api.attributes.AttributeDetails;
            import ua.danyazero.obsession.api.attributes.AttributeType;
            import ua.danyazero.obsession.blueprint.AttributeKind;
            import java.util.function.Consumer;

            class T {
                interface Attrs {
                    @AttributeDetails(value = "id", jsValue = "id", type = AttributeType.STATIC)
                    Attrs id(String value);

                    @AttributeDetails(value = "title", jsValue = "title", type = AttributeType.EFFECT, kind = AttributeKind.VALUE)
                    Attrs title(String value);

                    @AttributeDetails(value = "hidden", jsValue = "hidden", type = AttributeType.STATIC, kind = AttributeKind.BOOLEAN)
                    Attrs hidden(boolean value);

                    Attrs plain(String value);
                }

                static Object div(Consumer<Attrs> attributes) { return null; }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void chain_isLoweredInSourceOrder() throws Exception {
        var result = lower("Object x = div(a -> a.id(\"main\").title(\"hi\"));");

        assertEquals(2, result.attributes().size());
        var id = result.attributes().get(0);
        assertEquals("id", id.htmlName());
        assertEquals("id", id.jsName());
        var value = assertInstanceOf(LiteralExpression.class, id.value());
        assertEquals("main", value.value());
        assertEquals(LiteralKind.STRING, value.kind());
        assertEquals("title", result.attributes().get(1).htmlName());
        assertTrue(result.events().isEmpty());
        assertTrue(result.styles().isEmpty());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void singleAttribute_isLowered() throws Exception {
        var result = lower("Object x = div(a -> a.id(\"main\"));");

        assertEquals(1, result.attributes().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void kind_isCarriedFromDetails() throws Exception {
        var result = lower("Object x = div(a -> a.id(\"main\").title(\"hi\").hidden(true));");

        assertEquals(AttributeKind.VALUE, result.attributes().get(0).kind());
        assertEquals(AttributeKind.VALUE, result.attributes().get(1).kind());
        assertEquals(AttributeKind.BOOLEAN, result.attributes().get(2).kind());
    }

    @Test
    void methodWithoutDetails_isReported_andOthersAreKept() throws Exception {
        stubErrors();

        var result = lower("Object x = div(a -> a.id(\"main\").plain(\"p\").title(\"hi\"));");

        assertEquals(2, result.attributes().size());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_ATTRIBUTE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void attributeWithoutArguments_isReported_insteadOfThrowing() throws Exception {
        stubErrors();

        var result = lower("Object x = div(a -> a.hidden());");

        assertTrue(result.attributes().isEmpty());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_ATTRIBUTE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void blockBody_isNotAChain() throws Exception {
        stubErrors();

        var result = lower("Object x = div(a -> { a.id(\"main\"); });");

        assertSame(ElementAttributes.EMPTY, result);
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_ATTRIBUTES_NOT_A_CHAIN), any(Object[].class));
    }

    @Test
    void lambdaWithoutCalls_givesNoAttributes() throws Exception {
        var result = lower("Object x = div(a -> {});");

        assertTrue(result.attributes().isEmpty());
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }

    private ElementAttributes lower(String member) throws Exception {
        var fx = JavacFixture.compile(PRELUDE + "    " + member + "\n}\n");
        var scope = fx.scopeOfInitializer("x");
        var invocation = (MethodInvocationTree) scope.path().getLeaf();
        var lambda = (LambdaExpressionTree) invocation.getArguments().getFirst();

        var literals = new LiteralLowering(fx.javac, diagnostics);
        var variables = new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics);
        var values = new ValueLowering(fx.javac, variables, literals, diagnostics);
        var statements = new StatementLowering(values, diagnostics);
        var handlers = new HandlerLowering(fx.javac, values, variables, statements, diagnostics);
        var attribute = new AttributeLowering(fx.javac, values, handlers, diagnostics);

        return new AttributesLowering(attribute, diagnostics).lower(lambda, scope);
    }
}
