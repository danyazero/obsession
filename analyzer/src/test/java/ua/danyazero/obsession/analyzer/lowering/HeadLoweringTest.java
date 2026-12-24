package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.util.TreePath;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.Lowerings;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.PropField;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HeadNode;
import ua.danyazero.obsession.blueprint.expression.MemberExpression;
import ua.danyazero.obsession.blueprint.expression.NonNull;
import ua.danyazero.obsession.blueprint.expression.TextNode;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.lang.model.element.TypeElement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class HeadLoweringTest {

    private static final String PRELUDE = """
            import static ua.danyazero.obsession.api.elements.HeadElements.*;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.Head;
            import ua.danyazero.obsession.api.Load;
            import ua.danyazero.obsession.api.Page;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.component.HeadComponent;
            import ua.danyazero.obsession.api.component.ReactiveComponent;
            import ua.danyazero.obsession.api.view.HeadView;
            import ua.danyazero.obsession.api.view.ReactiveView;

            """;

    private static final String OPEN_GRAPH = """
            class OpenGraph implements HeadComponent {
                String title;
                OpenGraph(String title) { this.title = title; }
                public HeadView render() {
                    return headOf(meta(it -> it.property("og:title").content(title)));
                }
            }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    { when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR); }

    @Test
    void headOfAPage_isLoweredWithItsElementsAndHeadComponents() throws Exception {
        var fx = JavacFixture.compile(PRELUDE + """
                record Product(String name) { }

                @Page(path = "/product")
                class ProductPage implements ReactiveComponent {
                    @State Product product;

                    @Head
                    HeadView tags() {
                        return headOf(
                            title(product.name()),
                            meta(it -> it.name("description").content("A product")),
                            new OpenGraph(product.name())
                        );
                    }

                    public ReactiveView render() { return div(); }
                }
                """ + OPEN_GRAPH);

        var blueprint = LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 1)));

        var head = assertInstanceOf(HeadNode.class, blueprint.head());
        assertEquals(3, head.children().size());

        var title = assertInstanceOf(ElementNode.class, head.children().get(0));
        assertEquals("title", title.tag());
        var text = assertInstanceOf(TextNode.class, title.children().getFirst());
        var name = assertInstanceOf(MemberExpression.class, text.value());
        var product = assertInstanceOf(NonNull.class, name.of());
        assertEquals(VariableKind.STATE, assertInstanceOf(VariableExpression.class, product.value()).kind());

        var meta = assertInstanceOf(ElementNode.class, head.children().get(1));
        assertEquals("meta", meta.tag());
        assertEquals(2, meta.attributes().size());

        var openGraph = assertInstanceOf(ComponentReference.class, head.children().get(2));
        assertEquals("OpenGraph", openGraph.qualifiedName());
        assertEquals(List.of(new Target.Prop("title")), openGraph.arguments().getFirst().targets());
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void pageWithoutAHeadMethod_hasNoHead() throws Exception {
        var fx = JavacFixture.compile(PRELUDE + """
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    public ReactiveView render() { return null; }
                }
                """);

        assertNull(LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 0))).head());
    }

    @Test
    void headMethodWithoutPage_isReported() throws Exception {
        var fx = JavacFixture.compile(PRELUDE + """
                class Card implements ReactiveComponent {
                    @Head HeadView head() { return headOf(title("Card")); }
                    public ReactiveView render() { return null; }
                }
                """);

        LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 0)));

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_HEAD_NOT_ON_PAGE), eq("Card"), eq("head"));
    }

    @Test
    void twoHeadMethods_areReported() throws Exception {
        var fx = JavacFixture.compile(PRELUDE + """
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @Head HeadView head() { return headOf(title("Home")); }
                    @Head HeadView social() { return headOf(meta(it -> it.name("x").content("y"))); }
                    public ReactiveView render() { return null; }
                }
                """);

        LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 0)));

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_HEAD_DUPLICATE), eq("Home"), eq("head"), eq("social"));
    }

    @Test
    void headMethodWithAWrongSignature_isReported() throws Exception {
        var methods = List.of(
                "@Head String head() { return null; }",
                "@Head HeadView head(String name) { return headOf(title(name)); }"
        );
        for (var method : methods) {
            var diagnostics = mock(Diagnostics.class);
            when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
            var fx = JavacFixture.compile(PRELUDE + """
                    @Page(path = "/")
                    class Home implements ReactiveComponent {
                        %s
                        public ReactiveView render() { return null; }
                    }
                    """.formatted(method));

            var blueprint = LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 0)));

            verify(diagnostics).error(any(), eq(ErrorCode.PAGE_HEAD_SIGNATURE), eq("head"));
            assertTrue(blueprint.head().isError(), method);
        }
    }

    @Test
    void headComponent_isLoweredToAHeadBlueprint() throws Exception {
        var fx = JavacFixture.compile(PRELUDE + OPEN_GRAPH);
        var components = new Lowerings(fx.javac, diagnostics).components();
        var type = typeNamed(fx, 0);

        assertTrue(components.isHeadComponent(type));
        assertFalse(components.isComponent(type));

        var blueprint = LoweredUnits.headOf(components.lower(type));

        assertEquals("OpenGraph", blueprint.qualifiedName());
        assertEquals(List.of(new PropField("title", TypeRef.declared("java.lang", "String"), false, null)), blueprint.props());
        assertEquals(1, blueprint.constructors().size());
        var view = assertInstanceOf(HeadNode.class, blueprint.view());
        assertEquals("meta", assertInstanceOf(ElementNode.class, view.children().getFirst()).tag());
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void headComponentWithState_isReported() throws Exception {
        lowerHead("""
                class Tags implements HeadComponent {
                    @State String title;
                    public HeadView render() { return headOf(title(title)); }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.HEAD_COMPONENT_STATE), eq("Tags"), eq("title"));
    }

    @Test
    void headComponentWithALoader_isReported() throws Exception {
        lowerHead("""
                class Tags implements HeadComponent {
                    @Load void load() { }
                    public HeadView render() { return headOf(title("Tags")); }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.HEAD_COMPONENT_LOADER), eq("Tags"), eq("load"));
    }

    @Test
    void headComponentWithAHandler_isReported() throws Exception {
        lowerHead("""
                class Tags implements HeadComponent {
                    Runnable onShow;
                    Tags(Runnable onShow) { this.onShow = onShow; }
                    public HeadView render() { return headOf(title("Tags")); }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.HEAD_COMPONENT_HANDLER), eq("Tags"), eq("onShow"));
    }

    @Test
    void privateAndStaticHeadMethods_areAccepted_becauseNothingCallsThem() throws Exception {
        var methods = List.of(
                "@Head private HeadView head() { return headOf(title(\"Home\")); }",
                "@Head static HeadView head() { return headOf(title(\"Home\")); }"
        );
        for (var method : methods) {
            var fx = JavacFixture.compile(PRELUDE + """
                    @Page(path = "/")
                    class Home implements ReactiveComponent {
                        %s
                        public ReactiveView render() { return div(); }
                    }
                    """.formatted(method));

            var blueprint = LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 0)));

            assertInstanceOf(HeadNode.class, blueprint.head(), method);
        }
        verify(diagnostics, never()).error(any(), any(), any(Object[].class));
    }

    @Test
    void headComponentWithAHeadMethod_isReported() throws Exception {
        lowerHead("""
                class Tags implements HeadComponent {
                    @Head HeadView extra() { return headOf(title("Tags")); }
                    public HeadView render() { return headOf(title("Tags")); }
                }
                """);

        verify(diagnostics).error(any(), eq(ErrorCode.PAGE_HEAD_NOT_ON_PAGE), eq("Tags"), eq("extra"));
    }

    private void lowerHead(String source) throws Exception {
        var fx = JavacFixture.compile(PRELUDE + source);

        new Lowerings(fx.javac, diagnostics).components().lower(typeNamed(fx, 0));
    }

    private static TypeElement typeNamed(JavacFixture fx, int index) {
        var tree = fx.unit.getTypeDecls().get(index);

        return fx.javac.typeOf(TreePath.getPath(fx.unit, tree)).orElseThrow();
    }
}
