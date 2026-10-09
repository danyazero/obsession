package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.VariableTree;
import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.api.elements.ElementFactory;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.expression.TextNode;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ElementLoweringTest {
    private final Diagnostics diagnostics = mock(Diagnostics.class);
    private final AttributesLowering chain = mock(AttributesLowering.class);
    { when(chain.lower(any(), any())).thenReturn(ElementAttributes.EMPTY); }
    private final ElementNode sentinel = ElementNode.builder("sentinel", TagKind.NORMAL).build();
    private final ViewLowerer views = mock(ViewLowerer.class);
    private final TextNode text = new TextNode(new LiteralExpression("hello", LiteralKind.STRING));

    @Test
    void stringChild_isUnsupported() throws Exception {
        stubErrors();

        var result = lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    String text = "hello";
                    Object x = plain(text);
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void firstLambda_isDelegatedToAttributeChain_andNotLoweredAsChild() throws Exception {
        when(views.lower(any(), any())).thenReturn(sentinel);

        var element = assertInstanceOf(ElementNode.class, lower("""
                class T {
                    static Object div(Runnable attributes, Object... children) { return null; }
                    static Object plain(Object... children) { return null; }
                    Object x = div(() -> {}, plain());
                }
                """));

        verify(chain).lower(any(LambdaExpressionTree.class), any(Scope.class));
        assertEquals(1, element.children().size());
    }

    @Test
    void withoutLambda_attributeChainIsNotCalled() throws Exception {
        when(views.lower(any(), any())).thenReturn(sentinel);

        lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    Object x = plain(plain(), plain());
                }
                """);

        verifyNoInteractions(chain);
    }

    @Test
    void nonStringChild_reportsViewChildUnsupported_andFails() throws Exception {
        stubErrors();

        var result = lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    int number = 1;
                    Object x = plain(number);
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void everyInvalidChild_isReported() throws Exception {
        stubErrors();
        when(views.lower(any(), any())).thenReturn(sentinel);

        var result = lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    int number = 1;
                    Object x = plain(number, plain(), number);
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void invocationChild_isDelegatedToViewLowerer() throws Exception {
        when(views.lower(any(), any())).thenReturn(sentinel);

        var element = assertInstanceOf(ElementNode.class, lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    Object x = plain(plain());
                }
                """));

        assertEquals("div", element.tag());
        assertEquals(TagKind.NORMAL, element.kind());
        assertEquals(1, element.children().size());
        assertSame(sentinel, element.children().getFirst());
        verify(views).lower(any(MethodInvocationTree.class), any(Scope.class));
    }

    @Test
    void failedInvocationChild_failsElement() throws Exception {
        when(views.lower(any(), any())).thenReturn(Expression.ERROR);

        assertTrue(lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    Object x = plain(plain());
                }
                """).isError());
    }

    @Test
    void ternaryOfViews_becomesConditionExpression() throws Exception {
        when(views.lower(any(), any())).thenReturn(sentinel);

        var element = assertInstanceOf(ElementNode.class, lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    boolean flag = true;
                    Object x = plain(flag ? plain() : plain());
                }
                """));

        var condition = assertInstanceOf(ConditionExpression.class, element.children().getFirst());
        assertSame(sentinel, condition.left());
        assertSame(sentinel, condition.right());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ternaryWithNullBranch_isAllowed() throws Exception {
        when(views.lower(any(), any())).thenReturn(sentinel);

        var element = assertInstanceOf(ElementNode.class, lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    boolean flag = true;
                    Object x = plain(flag ? plain() : null);
                }
                """));

        var condition = assertInstanceOf(ConditionExpression.class, element.children().getFirst());
        assertSame(sentinel, condition.left());
        assertFalse(condition.right().isError());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ternaryOfTexts_isOneTextNode() throws Exception {
        when(views.lower(any(), any())).thenReturn(text);

        var element = assertInstanceOf(ElementNode.class, lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    boolean flag = true;
                    Object x = plain(flag ? plain() : plain());
                }
                """));

        var child = assertInstanceOf(TextNode.class, element.children().getFirst());
        assertInstanceOf(ConditionExpression.class, child.value());
        verifyNoInteractions(diagnostics);
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }

    private Expression lower(String source) throws Exception {
        var fx = JavacFixture.compile(source);
        var declarationScope = fx.scopeOfDeclaration("x");

        if (declarationScope.path().getLeaf() instanceof VariableTree variable
            && variable.getInitializer() instanceof MethodInvocationTree invocation) {

            return elementLowering(fx.javac).lower(invocation, factory(), declarationScope);
        }

        return null;
    }

    private ElementLowering elementLowering(Javac javac) {
        var literals = new LiteralLowering(javac, diagnostics);
        var values = new ValueLowering(javac, new VariableLowering(javac, literals, new Constructors(javac), diagnostics), literals, diagnostics);

        return new ElementLowering(javac, views, values, chain, diagnostics);
    }

    private static ElementFactory factory() {
        var factory = mock(ElementFactory.class);
        when(factory.value()).thenReturn("div");
        when(factory.kind()).thenReturn(TagKind.NORMAL);

        return factory;
    }
}
