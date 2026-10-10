package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.VariableTree;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ViewLoweringTest {
    private final Diagnostics diagnostics = mock(Diagnostics.class);
    private final AttributesLowering attributes = mock(AttributesLowering.class);
    { when(attributes.lower(any(), any())).thenReturn(ElementAttributes.EMPTY); }

    private static final String FACTORY = """
            class T {
                @ua.danyazero.obsession.api.elements.ElementFactory("div")
                static Object plain(Object... children) { return null; }
            """;

    @Test
    void stringChild_isUnsupported() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class T {
                    String text = "hello";
                    Object x = f(text);
                    static Object f(Object... children) { return null; }
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void nonStringChild_isUnsupported() throws Exception {
        stubErrors();

        var result = lowerChild("""
                class T {
                    int number = 1;
                    Object x = f(number);
                    static Object f(Object... children) { return null; }
                }
                """);

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void elementFactoryInvocation_becomesAnElementNode() throws Exception {
        var element = assertInstanceOf(ElementNode.class, lowerChild(FACTORY + """
                    Object x = f(plain());
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals("div", element.tag());
        assertEquals(TagKind.NORMAL, element.kind());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ternaryOfViews_becomesConditionExpression() throws Exception {
        var condition = assertInstanceOf(ConditionExpression.class, lowerChild(FACTORY + """
                    boolean flag = true;
                    Object x = f(flag ? plain() : plain());
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals("div", assertInstanceOf(ElementNode.class, condition.left()).tag());
        assertEquals("div", assertInstanceOf(ElementNode.class, condition.right()).tag());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ternaryWithNullBranch_isAllowed() throws Exception {
        var condition = assertInstanceOf(ConditionExpression.class, lowerChild(FACTORY + """
                    boolean flag = true;
                    Object x = f(flag ? plain() : null);
                    static Object f(Object... children) { return null; }
                }
                """));

        assertEquals("div", assertInstanceOf(ElementNode.class, condition.left()).tag());
        assertFalse(condition.right().isError());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void failedTernaryBranch_failsConditional() throws Exception {
        stubErrors();

        assertTrue(lowerChild(FACTORY + """
                    boolean flag = true;
                    String text = "hello";
                    Object x = f(flag ? plain(text) : plain());
                    static Object f(Object... children) { return null; }
                }
                """).isError());

        verify(diagnostics).error(any(), eq(ErrorCode.VIEW_CHILD_UNSUPPORTED), any(Object[].class));
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }

    /** Lowers the first argument of the invocation that initializes field {@code x}. */
    private Expression lowerChild(String source) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfDeclaration("x");

        if (scope.path().getLeaf() instanceof VariableTree variable
            && variable.getInitializer() instanceof MethodInvocationTree invocation) {

            return viewLowering(fx.javac).lower(invocation.getArguments().getFirst(), scope);
        }

        return null;
    }

    private ViewLowering viewLowering(Javac javac) {
        var literals = new LiteralLowering(javac, diagnostics);
        var values = new ValueLowering(javac, new VariableLowering(javac, literals, new Constructors(javac), diagnostics), literals, diagnostics);

        return new ViewLowering(javac, values, attributes, diagnostics);
    }
}
