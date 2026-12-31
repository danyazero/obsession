package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.VariableTree;
import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.elements.ElementFactory;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.expression.TextNode;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ElementLoweringTest {
    private final AttributesLowering chain = mock(AttributesLowering.class);
    { when(chain.lower(any(), any())).thenReturn(ElementAttributes.EMPTY); }
    private final ElementNode sentinel = ElementNode.builder("sentinel", TagKind.NORMAL, Position.NONE).build();
    private final ViewLowering views = mock(ViewLowering.class);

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
        verify(views, times(1)).lower(any(), any());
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
    void children_areDelegatedToViewLowering() throws Exception {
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
    void childrenKeepSourceOrder() throws Exception {
        var other = new TextNode(new LiteralExpression("other", LiteralKind.STRING, Position.NONE), Position.NONE);
        when(views.lower(any(), any())).thenReturn(sentinel, other);

        var element = assertInstanceOf(ElementNode.class, lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    Object x = plain(plain(), plain());
                }
                """));

        assertEquals(2, element.children().size());
        assertSame(sentinel, element.children().get(0));
        assertSame(other, element.children().get(1));
    }

    @Test
    void failedChild_failsElement_afterLoweringEveryChild() throws Exception {
        when(views.lower(any(), any())).thenReturn(Expression.ERROR, sentinel);

        assertTrue(lower("""
                class T {
                    static Object plain(Object... children) { return null; }
                    Object x = plain(plain(), plain());
                }
                """).isError());

        verify(views, times(2)).lower(any(), any());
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
        return new ElementLowering(javac, views, chain, mock(Diagnostics.class));
    }

    private static ElementFactory factory() {
        var factory = mock(ElementFactory.class);
        when(factory.value()).thenReturn("div");
        when(factory.kind()).thenReturn(TagKind.NORMAL);

        return factory;
    }
}
