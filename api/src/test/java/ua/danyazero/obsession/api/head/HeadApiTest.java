package ua.danyazero.obsession.api.head;

import org.junit.jupiter.api.Test;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.net.URI;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeadApiTest {

    private static final String IMPORTS = """
            import ua.danyazero.obsession.api.Page;
            import ua.danyazero.obsession.api.PageHead;
            import ua.danyazero.obsession.api.component.HeadComponent;
            import ua.danyazero.obsession.api.component.StaticComponent;
            import ua.danyazero.obsession.api.view.HeadView;
            import ua.danyazero.obsession.api.view.StaticView;
            import static ua.danyazero.obsession.api.elements.HeadElements.*;
            """;

    private static final String OPEN_GRAPH = """
            class OpenGraph implements HeadComponent {
                private final String title;
                OpenGraph(String title) { this.title = title; }
                public HeadView render() {
                    return headOf(meta(it -> it.property("og:title").content(title)));
                }
            }
            """;

    @Test
    void pageWithHead_compiles() throws Exception {
        assertTrue(compiles(IMPORTS + OPEN_GRAPH + """
                @Page(path = "/product")
                class ProductPage implements StaticComponent, PageHead {
                    String name = "Lamp";
                    public HeadView head() {
                        return headOf(
                            title(name),
                            meta(it -> it.name("description").content(name)),
                            link(it -> it.rel("canonical").href("/product")),
                            base(it -> it.href("/")),
                            new OpenGraph(name)
                        );
                    }
                    public StaticView render() { return null; }
                }
                """));
    }

    @Test
    void headComponentInTheBody_doesNotCompile() throws Exception {
        assertFalse(compiles(IMPORTS + OPEN_GRAPH + """
                import static ua.danyazero.obsession.api.elements.StaticElements.div;
                class Body implements StaticComponent {
                    public StaticView render() { return div(new OpenGraph("x")); }
                }
                """));
    }

    @Test
    void bodyComponentInTheHead_doesNotCompile() throws Exception {
        assertFalse(compiles(IMPORTS + """
                class Body implements StaticComponent {
                    public StaticView render() { return null; }
                }
                class Head implements HeadComponent {
                    public HeadView render() { return headOf(new Body()); }
                }
                """));
    }

    private static boolean compiles(String source) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var file = new SimpleJavaFileObject(URI.create("string:///Source.java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
        var output = Files.createTempDirectory("head-api");
        var options = List.of("-proc:none", "-d", output.toString(), "-classpath", System.getProperty("java.class.path"));

        return compiler.getTask(null, null, diagnostics, options, null, List.of(file)).call();
    }
}
