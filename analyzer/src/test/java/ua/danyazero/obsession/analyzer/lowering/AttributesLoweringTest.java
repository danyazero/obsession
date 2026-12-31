package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.lowering.style.Styles;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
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
            import ua.danyazero.obsession.api.style.*;
            import java.util.function.Consumer;

            class T {
                interface Attrs {
                    @AttributeDetails(value = "id", jsValue = "id", type = AttributeType.STATIC)
                    Attrs id(String value);

                    @AttributeDetails(value = "title", jsValue = "title", type = AttributeType.EFFECT, kind = AttributeKind.VALUE)
                    Attrs title(String value);

                    @AttributeDetails(value = "hidden", jsValue = "hidden", type = AttributeType.STATIC, kind = AttributeKind.BOOLEAN)
                    Attrs hidden(boolean value);

                    @AttributeDetails(value = "style", jsValue = "style", type = AttributeType.STYLE)
                    Attrs style(Style... value);
                    
                    @AttributeDetails(value = "class", jsValue = "className", type = AttributeType.STATIC, kind = AttributeKind.CLASS)
                    Attrs cls(String value);

                    Attrs plain(String value);

                    @AttributeDetails(value = "onclick", jsValue = "click", type = AttributeType.EVENT, delegated = true)
                    Attrs onClick(Runnable handler);

                    @AttributeDetails(value = "onfocus", jsValue = "focus", type = AttributeType.EVENT)
                    Attrs onFocus(Runnable handler);
                }

                static Object div(Consumer<Attrs> attributes) { return null; }
            """;

    private Styles styles;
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
    void delegatedFlag_isCarriedFromDetails_andIsOffByDefault() throws Exception {
        var result = lower("Object x = div(a -> a.onClick(() -> {}).onFocus(() -> {}));");

        assertEquals(2, result.events().size());
        assertEquals("click", result.events().get(0).jsName());
        assertTrue(result.events().get(0).delegated());
        assertEquals("focus", result.events().get(1).jsName());
        assertFalse(result.events().get(1).delegated());
        verifyNoInteractions(diagnostics);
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

    @Test
    void style_becomesTheClassAttribute() throws Exception {
        var result = lower("Object x = div(a -> a.style(s -> s.color(NamedColor.RED)));");
    
        assertEquals(1, result.attributes().size());
        var attribute = result.attributes().getFirst();
        assertEquals("class", attribute.htmlName());
        assertEquals(AttributeKind.CLASS, attribute.kind());
        assertEquals(Concat.string(styles.rulesOf("T").getFirst().className()), attribute.value());
        assertTrue(result.styles().isEmpty());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void style_isMergedIntoAnExistingClass() throws Exception {
        var result = lower("Object x = div(a -> a.cls(\"card\").style(s -> s.color(NamedColor.RED)));");
    
        assertEquals(1, result.attributes().size());
        var value = assertInstanceOf(LiteralExpression.class, result.attributes().getFirst().value());
        assertEquals("card " + styles.rulesOf("T").getFirst().className(), Concat.textOf(value));
    }

    @Test
    void severalStyles_areMergedInSourceOrder() throws Exception {
        lower("Object x = div(a -> a.style(s -> s.color(NamedColor.RED)).style(s -> s.color(NamedColor.BLUE)));");
    
        assertEquals(1, styles.rulesOf("T").size());
        assertEquals("blue", styles.rulesOf("T").getFirst().value());
    }

    @Test
    void severalStylesInOneCall_areMergedInSourceOrder() throws Exception {
        var result = lower("Object x = div(a -> a.style(s -> s.color(NamedColor.RED), s -> s.color(NamedColor.GREEN), s -> s.color(NamedColor.BLUE)));");

        assertEquals(1, result.attributes().size());
        assertEquals(1, styles.rulesOf("T").size());
        assertEquals("blue", styles.rulesOf("T").getFirst().value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void styleWithoutAStyle_isReported() throws Exception {
        var result = lower("Object x = div(a -> a.style().id(\"main\"));");

        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_STYLE_EMPTY), any(Object[].class));
        assertTrue(styles.rulesOf("T").isEmpty());
        assertEquals(1, result.attributes().size());
    }

    @Test
    void dynamicStyleInALaterArgument_becomesAStyleVariable() throws Exception {
        var result = lower("String gap; Object x = div(a -> a.style(s -> s.color(NamedColor.RED), s -> s.custom(\"--gap\", gap)));");

        assertEquals(1, result.styles().size());
        assertEquals(1, result.attributes().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void dynamicStyle_becomesAStyleVariable() throws Exception {
        var result = lower("String gap; Object x = div(a -> a.style(s -> s.custom(\"--gap\", gap)));");
    
        assertEquals(1, result.styles().size());
        assertEquals(1, result.attributes().size());
    }

    @Test
    void withoutStyle_declaresNoRules() throws Exception {
        lower("Object x = div(a -> a.id(\"main\"));");
    
        assertTrue(styles.rulesOf("T").isEmpty());
    }

    private ElementAttributes lower(String member) throws Exception {
        var fx = JavacFixture.compile(PRELUDE + "    " + member + "\n}\n");
        var scope = fx.scopeOfInitializer("x");
        var invocation = (MethodInvocationTree) scope.path().getLeaf();
        var lambda = (LambdaExpressionTree) invocation.getArguments().getFirst();

        var literals = new LiteralLowering(fx.javac, diagnostics);
        var variables = new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics);
        var values = new ValueLowering(fx.javac, variables, literals, diagnostics);
        var statements = new StatementLowering(fx.javac, values, diagnostics);
        var handlers = new HandlerLowering(fx.javac, values, variables, statements, diagnostics);
        var attribute = new AttributeLowering(fx.javac, values, handlers, new MountLowering(fx.javac, values, variables, diagnostics), diagnostics);
        styles = new Styles(fx.javac, values, diagnostics);

        return new AttributesLowering(attribute, styles, diagnostics).lower(lambda, scope);
    }
}
