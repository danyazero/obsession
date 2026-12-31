package ua.danyazero.obsession.generator.java;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.generator.names.PageFiles;

import java.util.List;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import static org.junit.jupiter.api.Assertions.*;

public class JavaPageShellTest {

    private static final PageFiles FILES = new PageFiles("k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", List.of(), null);

    @Test
    void shell_makesThePage_andWritesTheHead_theRoot_theStateBlock_andTheScript_orTheFailureInPlaceOfTheRootAndTheBlock() {
        assertEquals("""
                package app;
                
                import java.io.IOException;
                import ua.danyazero.obsession.runtime.Boundary;
                import ua.danyazero.obsession.runtime.Dependencies;
                import ua.danyazero.obsession.runtime.Html;
                import ua.danyazero.obsession.runtime.PageRender;
                import ua.danyazero.obsession.runtime.PageRequest;
                import ua.danyazero.obsession.runtime.PageResponse;
                import ua.danyazero.obsession.runtime.PageShell;
                import ua.danyazero.obsession.runtime.PageUrls;
                import ua.danyazero.obsession.runtime.RenderContext;
                import ua.danyazero.obsession.runtime.StateCodec;
                
                public final class Home$$Page implements PageShell {
                
                    private static final byte[] C0 = Html.bytes("<!DOCTYPE html><html lang=\\"en\\"><head><meta charset=\\"utf-8\\"><title>Home</title>");
                    private static final byte[] C1 = Html.bytes("<meta name=\\"o:actions\\"");
                    private static final byte[] C2 = Html.bytes("><link rel=\\"modulepreload\\"");
                    private static final byte[] C3 = Html.bytes("></head><body>");
                    private static final byte[] C4 = Html.bytes("<script type=\\"module\\"");
                    private static final byte[] C5 = Html.bytes("></script></body></html>");
                
                    public Home$$Page() { }
                
                    @Override
                    public PageRender create(PageRequest request) {
                        var self = new Home();
                        return (response, urls, codec, dependencies) -> render(self, response, urls, codec, dependencies);
                    }
                
                    public static void render(Home self, PageResponse response, PageUrls urls, StateCodec codec, Dependencies dependencies) throws IOException {
                        var ctx = new RenderContext(response.body(), dependencies);
                        documentStart(ctx);
                        assets(ctx, urls);
                        ctx.flush();
                        try {
                            Home$$Renderer.render(self, ctx, Boundary.id(0));
                            ctx.stateBlock(codec);
                        } catch (Exception e) {
                            ctx.fail(e, codec);
                        }
                        documentEnd(ctx, urls);
                    }
                
                    private static void documentStart(RenderContext ctx) throws IOException {
                        ctx.write(C0);
                    }
                
                    private static void assets(RenderContext ctx, PageUrls urls) throws IOException {
                        ctx.write(C1);
                        ctx.attribute("content", urls.actions());
                        ctx.write(C2);
                        ctx.attribute("href", urls.assets() + "k3f9a.1a2b3c4d.js");
                        ctx.write(C2);
                        ctx.attribute("href", urls.assets() + "runtime.4f2a9c1e.js");
                        ctx.write(C3);
                    }
                
                    private static void documentEnd(RenderContext ctx, PageUrls urls) throws IOException {
                        ctx.write(C4);
                        ctx.attribute("src", urls.assets() + "k3f9a.1a2b3c4d.js");
                        ctx.write(C5);
                        ctx.end();
                    }
                }
                """, JavaPageShell.print(null, page("app.Home", new PageConfig("/", "Home", "en", List.of())), FILES, List.of()));
    }

    @Test
    void sharedConstants_areReadWhenTheShellLoads_andThoseOfTheHeadStayOnTheServer() {
        var email = new SharedConstant("lib.Forms", "EMAIL", Position.NONE);
        var title = new SharedConstant("app.Titles", "HOME", Position.NONE);
        var head = new HeadNode(List.of(
                element("title", TagKind.NORMAL, List.of(), new TextNode(new BinaryExpression(title, BinaryOperator.ADD, email, Position.NONE), Position.NONE))
        ), Position.NONE);

        var printed = JavaPageShell.print(head, page("app.Home", new PageConfig("/", "", "en", List.of())), FILES, List.of(email));

        assertTrue(printed.contains("import lib.Forms;\n"), printed);
        assertTrue(printed.contains("private static final Object C0 = Forms.EMAIL;\n"), printed);
        assertTrue(printed.contains(" = Titles.HOME;\n"), printed);
        assertEquals(1, printed.split(" = Forms.EMAIL;", -1).length - 1, printed);
        assertTrue(printed.contains("""
                            Home$$Renderer.render(self, ctx, Boundary.id(0));
                            ctx.constant("lib.Forms#EMAIL", C0);
                            ctx.stateBlock(codec);
                """), printed);
        assertFalse(printed.contains("app.Titles#HOME"), printed);
        assertTrue(printed.contains("ctx.text(Titles.HOME + Forms.EMAIL);"), printed);
    }

    @Test
    void loadersOfThePage_andItsHead_runBeforeTheCommit_andTheirFailureGivesStatus500WithAFullDocument() {
        var head = new HeadNode(List.of(
                element("title", TagKind.NORMAL, List.of(), new TextNode(state("name"), Position.NONE))
        ), Position.NONE);
        var page = page("app.Home", new PageConfig("/", "", "en", List.of()),
                List.of(new Loader("load", List.of("app.service.ProductService")), new Loader("count", List.of())));

        var printed = JavaPageShell.print(head, page, FILES, List.of());

        assertTrue(printed.contains("""
                    public static void render(Home self, PageResponse response, PageUrls urls, StateCodec codec, Dependencies dependencies) throws IOException {
                        var ctx = new RenderContext(response.body(), dependencies);
                        documentStart(ctx);
                        try {
                            self.load(ctx.dependency(ProductService.class));
                            self.count();
                            head(self, ctx);
                        } catch (Exception e) {
                            response.status(500);
                            ctx.discard();
                            documentStart(ctx);
                            assets(ctx, urls);
                            ctx.flush();
                            ctx.fail(e, codec);
                            documentEnd(ctx, urls);
                            return;
                        }
                        assets(ctx, urls);
                        ctx.flush();
                        try {
                            Home$$Renderer.render(self, ctx, Boundary.id(0));
                """), printed);
        assertTrue(printed.contains("""
                    private static void head(Home self, RenderContext ctx) throws IOException {
                        ctx.write(C1);
                        ctx.text(self.name);
                        ctx.write(C2);
                    }
                """), printed);
    }

    @Test
    void localOfTheHead_isDeclaredBeforeTheMarkupThatReadsIt() {
        var type = TypeRef.declared("java.lang", "String");
        var title = element("title", TagKind.NORMAL, List.of(), new TextNode(new VariableExpression("t", VariableKind.DERIVED, Position.NONE), Position.NONE));
        var head = new HeadNode(List.of(new LetExpression(
                List.of(new LocalBinding("t", type, type, state("name"), Position.NONE)), title, Position.NONE)), Position.NONE);

        var printed = JavaPageShell.print(head, page("app.Home", new PageConfig("/", "", "en", List.of())), FILES, List.of());

        assertTrue(printed.contains("""
                        String t$ = self.name;
                        ctx.write(C1);
                        ctx.text(t$);
                """), printed);
    }

    @Test
    void pageWithParams_isMadeWithThem_inTheOrderOfItsConstructor_eachReadAndParsedAsItsSourceAndTypeSay() {
        var params = List.of(
                new PageParam("slug", PageParam.Source.PATH, new ParamType.StringType()),
                new PageParam("id", PageParam.Source.PATH, new ParamType.LongType()),
                new PageParam("page", PageParam.Source.QUERY, new ParamType.IntType()),
                new PageParam("done", PageParam.Source.OPTIONAL_QUERY, new ParamType.BooleanType()),
                new PageParam("tab", PageParam.Source.QUERY, new ParamType.EnumType("app.tasks.Tab")));

        var printed = JavaPageShell.print(null, page("app.Home", new PageConfig("/{slug}/{id}", "Home", "en", params)), FILES, List.of());

        assertTrue(printed.contains("""
                    @Override
                    public PageRender create(PageRequest request) {
                        var self = new Home(
                            PageParams.path(request, "slug", PageParams::asString),
                            PageParams.path(request, "id", PageParams::asLong),
                            PageParams.query(request, "page", PageParams::asInt),
                            PageParams.optionalQuery(request, "done", PageParams::asBoolean),
                            PageParams.query(request, "tab", PageParams.asEnum(Tab.class))
                        );
                        return (response, urls, codec, dependencies) -> render(self, response, urls, codec, dependencies);
                    }
                """), printed);
        assertTrue(printed.contains("import app.tasks.Tab;\n"), printed);
        assertTrue(printed.contains("import ua.danyazero.obsession.runtime.PageParams;\n"), printed);
    }

    @Test
    void pageWithLoaders_andWithoutAHead_runsOnlyTheLoadersBeforeTheCommit() {
        var page = page("app.Home", new PageConfig("/", "Home", "en", List.of()), List.of(new Loader("load", List.of())));

        var printed = JavaPageShell.print(null, page, FILES, List.of());

        assertTrue(printed.contains("""
                        documentStart(ctx);
                        try {
                            self.load();
                        } catch (Exception e) {
                """), printed);
        assertFalse(printed.contains("head(self, ctx)"), printed);
    }

    @Test
    void queriesOfThePage_runBeforeTheCommit_beforeItsHead() {
        var head = new HeadNode(List.of(element("title", TagKind.NORMAL, List.of(), new TextNode(new QueryData("title", Position.NONE), Position.NONE))), Position.NONE);
        var query = new QueryField("title", TypeRef.declared("java.lang", "String"), "title$k3f9a", List.of("app.service.ProductService"), List.of(), 0, null);
        var page = new ComponentBlueprint("app.Home", "Home", "Home.java", true, new PageConfig("/", "", "en", List.of()), null,
                List.of(), List.of(), List.of(), List.of(), List.of(query), List.of(), List.of(), List.of(), List.of(), null);

        var printed = JavaPageShell.print(head, page, FILES, List.of());

        assertTrue(printed.contains("""
                        try {
                            ctx.query("app.Home.title", self.title, () -> Home$$Actions.title$k3f9a(ctx.dependency(ProductService.class)));
                            head(self, ctx);
                        } catch (Exception e) {
                """), printed);
        assertTrue(JavaPageShell.print(null, page, FILES, List.of()).contains("ctx.query(\"app.Home.title\""));
    }

    @Test
    void stylesheet_isLinkedAfterThePreloads() {
        var files = new PageFiles("k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", List.of(), "k3f9a.9e8d7c6b.css");

        var printed = JavaPageShell.print(null, page("app.Home", new PageConfig("/", "Home", "en", List.of())), files, List.of());

        assertTrue(printed.contains("""
                        ctx.attribute("href", urls.assets() + "runtime.4f2a9c1e.js");
                        ctx.write(C3);
                        ctx.attribute("href", urls.assets() + "k3f9a.9e8d7c6b.css");
                        ctx.write(C4);
                    }
                """), printed);
        assertTrue(printed.contains("C3 = Html.bytes(\"><link rel=\\\"stylesheet\\\"\");"), printed);
    }

    @Test
    void modulesOfThePage_arePreloadedAfterTheRuntime() {
        var files = new PageFiles("k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", List.of("acme-charts/charts.js", "acme-forms/validators.js"), null);

        var printed = JavaPageShell.print(null, page("app.Home", new PageConfig("/", "Home", "en", List.of())), files, List.of());

        assertTrue(printed.contains("""
                        ctx.attribute("href", urls.assets() + "runtime.4f2a9c1e.js");
                        ctx.write(C2);
                        ctx.attribute("href", urls.assets() + "js/acme-charts/charts.js");
                        ctx.write(C2);
                        ctx.attribute("href", urls.assets() + "js/acme-forms/validators.js");
                        ctx.write(C3);
                    }
                """), printed);
        assertTrue(printed.contains("C2 = Html.bytes(\"><link rel=\\\"modulepreload\\\"\");"), printed);
    }

    @Test
    void titleAndLang_areEscaped_whenTheShellIsPrinted() {
        var printed = JavaPageShell.print(null, page("app.Home", new PageConfig("/", "Tom & <Jerry>", "en\"x", List.of())), FILES, List.of());

        assertTrue(printed.contains("<html lang=\\\"en&quot;x\\\"><head><meta charset=\\\"utf-8\\\"><title>Tom &amp; &lt;Jerry></title>"), printed);
    }

    @Test
    void pageInTheUnnamedPackage_callsItsRendererThere() {
        var printed = JavaPageShell.print(null, page("Home", new PageConfig("/", "Home", "en", List.of())), FILES, List.of());

        assertTrue(printed.startsWith("import java.io.IOException;\n"), printed);
        assertTrue(printed.contains("            Home$$Renderer.render(self, ctx, Boundary.id(0));\n"), printed);
    }

    @Test
    void componentThatIsNotAPage_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> JavaPageShell.print(null, page("app.Counter", null), FILES, List.of()));
    }

    @Test
    void pageWithoutATitle_writesNoTitle() {
        var printed = JavaPageShell.print(null, page("app.Home", new PageConfig("/", "", "en", List.of())), FILES, List.of());

        assertTrue(printed.contains("C0 = Html.bytes(\"<!DOCTYPE html><html lang=\\\"en\\\"><head><meta charset=\\\"utf-8\\\">\");"), printed);
        assertFalse(printed.contains("<title>"), printed);
    }

    @Test
    void constantHead_isWrittenWithTheMarkupOfTheFramework_beforeThePreloads() {
        var head = new HeadNode(List.of(
                element("title", TagKind.NORMAL, List.of(), new TextNode(string("Tom & Jerry"), Position.NONE)),
                element("meta", TagKind.VOID, List.of(attribute("name", string("description")), attribute("content", string("A \"show\"")))),
                element("link", TagKind.VOID, List.of(new Attribute("href", "href", string("javascript:x"), AttributeKind.URL, Position.NONE)))
        ), Position.NONE);

        var printed = JavaPageShell.print(head, page("app.Home", new PageConfig("/", "", "en", List.of())), FILES, List.of());

        assertTrue(printed.contains("C1 = Html.bytes(\"<title>Tom &amp; Jerry</title>"
                + "<meta name=\\\"description\\\" content=\\\"A &quot;show&quot;\\\">"
                + "<link href=\\\"about:invalid\\\">\");"), printed);
        assertTrue(printed.contains("""
                    private static void head(Home self, RenderContext ctx) throws IOException {
                        ctx.write(C1);
                    }
                """), printed);
    }

    @Test
    void headWithValuesOfThePage_writesThemInJava_withoutBoundaries() {
        var head = new HeadNode(List.of(
                element("title", TagKind.NORMAL, List.of(), new TextNode(state("name"), Position.NONE)),
                element("meta", TagKind.VOID, List.of(attribute("name", string("description")), attribute("content", state("summary"))))
        ), Position.NONE);

        var printed = JavaPageShell.print(head, page("app.Home", new PageConfig("/", "", "en", List.of())), FILES, List.of());

        assertTrue(printed.contains("""
                        ctx.write(C1);
                        ctx.text(self.name);
                        ctx.write(C2);
                        ctx.attribute("content", self.summary);
                        ctx.write(C3);
                    }
                """), printed);
        assertTrue(printed.contains("C2 = Html.bytes(\"</title><meta name=\\\"description\\\"\");"), printed);
        assertFalse(printed.contains("<!--"), printed);
        assertFalse(printed.contains("o:id"), printed);
    }

    @Test
    void conditionInTheHead_becomesAnIf() {
        var head = new HeadNode(List.of(new ConditionExpression(
                state("hidden"),
                element("meta", TagKind.VOID, List.of(attribute("name", string("robots")), attribute("content", string("noindex")))),
                new LiteralExpression(null, LiteralKind.NULL, Position.NONE),
                Position.NONE)), Position.NONE);

        var printed = JavaPageShell.print(head, page("app.Home", new PageConfig("/", "", "en", List.of())), FILES, List.of());

        assertTrue(printed.contains("""
                    private static void head(Home self, RenderContext ctx) throws IOException {
                        if (self.hidden) {
                            ctx.write(C1);
                        }
                    }
                """), printed);
        assertTrue(printed.contains("C1 = Html.bytes(\"<meta name=\\\"robots\\\" content=\\\"noindex\\\">\");"), printed);
    }

    @Test
    void headWithANodeThatIsNotOfTheHead_isRejected() {
        var head = new HeadNode(List.of(new SlotExpression("body", Position.NONE)), Position.NONE);

        assertThrows(IllegalArgumentException.class,
                () -> JavaPageShell.print(head, page("app.Home", new PageConfig("/", "", "en", List.of())), FILES, List.of()));
    }

    private static ElementNode element(String tag, TagKind kind, List<Attribute> attributes, Expression... children) {
        return new ElementNode(tag, kind, attributes, List.of(), List.of(), null, List.of(children), Position.NONE);
    }

    private static Attribute attribute(String name, Expression value) {
        return new Attribute(name, name, value, AttributeKind.VALUE, Position.NONE);
    }

    private static LiteralExpression string(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, Position.NONE);
    }

    private static VariableExpression state(String name) {
        return new VariableExpression(name, VariableKind.STATE, Position.NONE);
    }

    private static ComponentBlueprint page(String name, PageConfig config) {
        return page(name, config, List.of());
    }

    private static ComponentBlueprint page(String name, PageConfig config, List<Loader> loaders) {
        var simpleName = name.substring(name.lastIndexOf('.') + 1);
        return new ComponentBlueprint(name, simpleName, simpleName + ".java", true, config, null, List.of(), List.of(), List.of(), loaders, List.of(), List.of(), List.of(), List.of(), List.of(), null);
    }
}
