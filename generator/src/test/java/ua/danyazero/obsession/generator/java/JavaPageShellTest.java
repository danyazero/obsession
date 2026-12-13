package ua.danyazero.obsession.generator.java;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.generator.names.PageFiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class JavaPageShellTest {

    private static final PageFiles FILES = new PageFiles("k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", null);

    @Test
    void shell_makesThePage_andWritesTheHead_theRoot_theStateBlock_andTheScript_orTheFailureInPlaceOfTheRootAndTheBlock() {
        assertEquals("""
                package app;
                
                import java.io.IOException;
                import java.io.OutputStream;
                import ua.danyazero.obsession.runtime.Boundary;
                import ua.danyazero.obsession.runtime.Dependencies;
                import ua.danyazero.obsession.runtime.Html;
                import ua.danyazero.obsession.runtime.PageShell;
                import ua.danyazero.obsession.runtime.RenderContext;
                import ua.danyazero.obsession.runtime.StateCodec;
                
                public final class Home$$Page implements PageShell {
                
                    private static final byte[] C0 = Html.bytes("<!DOCTYPE html><html lang=\\"en\\"><head><meta charset=\\"utf-8\\"><title>Home</title><link rel=\\"modulepreload\\"");
                    private static final byte[] C1 = Html.bytes("><link rel=\\"modulepreload\\"");
                    private static final byte[] C2 = Html.bytes("></head><body>");
                    private static final byte[] C3 = Html.bytes("<script type=\\"module\\"");
                    private static final byte[] C4 = Html.bytes("></script></body></html>");
                
                    public Home$$Page() { }
                
                    @Override
                    public void render(OutputStream out, String assets, StateCodec codec, Dependencies dependencies) throws IOException {
                        render(new Home(), out, assets, codec, dependencies);
                    }
                
                    public static void render(Home self, OutputStream out, String assets, StateCodec codec, Dependencies dependencies) throws IOException {
                        var ctx = new RenderContext(out, dependencies);
                        ctx.write(C0);
                        ctx.attribute("href", assets + "k3f9a.1a2b3c4d.js");
                        ctx.write(C1);
                        ctx.attribute("href", assets + "runtime.4f2a9c1e.js");
                        ctx.write(C2);
                        ctx.flush();
                        try {
                            Home$$Renderer.render(self, ctx, Boundary.id(0));
                            ctx.stateBlock(codec);
                        } catch (Exception e) {
                            ctx.fail(e, codec);
                        }
                        ctx.write(C3);
                        ctx.attribute("src", assets + "k3f9a.1a2b3c4d.js");
                        ctx.write(C4);
                        ctx.end();
                    }
                }
                """, JavaPageShell.print(page("app.Home", new PageConfig("/", "Home", "en")), FILES));
    }

    @Test
    void stylesheet_isLinkedAfterThePreloads() {
        var files = new PageFiles("k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", "k3f9a.9e8d7c6b.css");

        var printed = JavaPageShell.print(page("app.Home", new PageConfig("/", "Home", "en")), files);

        assertTrue(printed.contains("""
                        ctx.attribute("href", assets + "runtime.4f2a9c1e.js");
                        ctx.write(C2);
                        ctx.attribute("href", assets + "k3f9a.9e8d7c6b.css");
                        ctx.write(C3);
                        ctx.flush();
                """), printed);
        assertTrue(printed.contains("C2 = Html.bytes(\"><link rel=\\\"stylesheet\\\"\");"), printed);
    }

    @Test
    void titleAndLang_areEscaped_whenTheShellIsPrinted() {
        var printed = JavaPageShell.print(page("app.Home", new PageConfig("/", "Tom & <Jerry>", "en\"x")), FILES);

        assertTrue(printed.contains("<html lang=\\\"en&quot;x\\\"><head><meta charset=\\\"utf-8\\\"><title>Tom &amp; &lt;Jerry></title>"), printed);
    }

    @Test
    void pageInTheUnnamedPackage_callsItsRendererThere() {
        var printed = JavaPageShell.print(page("Home", new PageConfig("/", "Home", "en")), FILES);

        assertTrue(printed.startsWith("import java.io.IOException;\n"), printed);
        assertTrue(printed.contains("        Home$$Renderer.render(self, ctx, Boundary.id(0));\n"), printed);
    }

    @Test
    void componentThatIsNotAPage_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> JavaPageShell.print(page("app.Counter", null), FILES));
    }

    private static ComponentBlueprint page(String name, PageConfig config) {
        var simpleName = name.substring(name.lastIndexOf('.') + 1);
        return new ComponentBlueprint(name, simpleName, simpleName + ".java", true, config, null, List.of(), List.of(), List.of(), List.of(), List.of(), null);
    }
}
