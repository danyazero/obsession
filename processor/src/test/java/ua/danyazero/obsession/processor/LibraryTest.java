package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

public class LibraryTest {

    private static final String BADGE = """
            package lib.ui;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.elements.StaticElements;
            import ua.danyazero.obsession.api.view.*;
            public class Badge implements StaticComponent {
                public String label;
                public Badge(String label) { this.label = label; }
                public StaticView render() { return StaticElements.p(Text.of(label)); }
            }
            """;

    private static final String COUNTER = """
            package lib.ui;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            public class Counter implements ReactiveComponent {
                @State int n;
                public Runnable onPress;
                public Counter(int start, Runnable onPress) { this.n = start; this.onPress = onPress; }
                public ReactiveView render() { return div(Text.of(n)); }
            }
            """;

    private static final String HEADER = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            """;

    private static final String HOME = HEADER + """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                public ReactiveView render() { return div(new lib.ui.Badge("new")); }
            }
            """;

    private static final String HOME_WITH_COUNTER = HEADER + """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                @State int done;
                public ReactiveView render() { return div(new lib.ui.Counter(5, () -> done++)); }
            }
            """;

    private static final String PANEL = """
            package lib.ui;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            public class Panel implements ReactiveComponent {
                public int count;
                public Panel(int count) { this.count = count; }
                public ReactiveView render() { return div(new Half(count)); }
            }
            """;

    private static final String HOME_WITH_PANEL = HEADER + """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                @State int done;
                public ReactiveView render() { return div(new lib.ui.Panel(done)); }
            }
            """;

    private static final String GROUP = """
            package lib.ui;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            public class Group implements ReactiveComponent {
                public ReactiveView render() { return div(new Tag("a")); }
            }
            """;

    private static final String HOME_WITH_GROUP = HEADER + """
            @ua.danyazero.obsession.api.Page(path = "/")
            class Home implements ReactiveComponent {
                public ReactiveView render() { return div(new lib.ui.Group()); }
            }
            """;

    @TempDir
    Path library;

    private final ObsessionProcessor processor = new ObsessionProcessor();

    @Test
    void componentOfAnotherModule_isLinkedIntoThePage() throws IOException {
        buildLibrary(true, "Badge", BADGE);

        var result = Compilation.run(processor, classpath(), HOME);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        var link = processor.getLinks().get("Home");
        assertFalse(link.hasErrors(), link.problems().toString());

        var home = assertInstanceOf(ElementNode.class, link.viewOf("Home"));
        var badge = assertInstanceOf(ElementNode.class, home.children().getFirst());
        assertEquals("p", badge.tag());
    }

    @Test
    void componentOfALibraryJar_isLinkedIntoThePage() throws IOException {
        buildLibrary(true, "Counter", COUNTER);
        var jar = jar(library);

        var result = Compilation.run(processor, List.of("-classpath", jar + File.pathSeparator + System.getProperty("java.class.path")), HOME_WITH_COUNTER);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.generatedSource("Home$$Renderer").orElseThrow().contains("Counter$$Renderer.render(new Counter(5, (Runnable) Callbacks::none), ctx, Boundary.id(0));"));
    }

    @Test
    void sharedConstantOfALibraryComponent_isWrittenByTheShellOfThePage() throws IOException {
        buildLibrary(true, "Badge", BADGE.replace("public String label;", "public static final String MARK = \"new\".strip();\n    public String label;")
                .replace("Text.of(label)", "Text.of(label + MARK)"));

        var result = Compilation.run(processor, classpath(), HOME);

        assertEquals(List.of(), result.errors());
        var shell = result.generatedSource("Home$$Page").orElseThrow();
        assertTrue(shell.contains("private static final Object C0 = Badge.MARK;"), shell);
        assertTrue(shell.contains("ctx.constant(\"lib.ui.Badge#MARK\", C0);"), shell);
    }

    @Test
    void propOfAComponentOfAnotherModule_isTheArgumentOfTheConstructor() throws IOException {
        buildLibrary(true, "Badge", BADGE);

        Compilation.run(processor, classpath(), HOME);

        var home = assertInstanceOf(ElementNode.class, processor.getLinks().get("Home").viewOf("Home"));
        assertFalse(home.children().isEmpty());
        var badge = assertInstanceOf(ElementNode.class, home.children().getFirst());
        assertFalse(badge.children().isEmpty());
        var text = assertInstanceOf(TextNode.class, badge.children().getFirst());
        assertEquals("new", assertInstanceOf(LiteralExpression.class, text.value()).value());
    }

    @Test
    void seedAndCallbackOfAComponentOfAnotherModule_arriveWhereTheBlueprintSaysThey_do() throws IOException {
        buildLibrary(true, "Counter", COUNTER);

        var result = Compilation.run(processor, classpath(), HOME_WITH_COUNTER);

        assertTrue(result.errors().isEmpty(), result.errors().toString());
        var link = processor.getLinks().get("Home");
        assertFalse(link.hasErrors(), link.problems().toString());

        var home = assertInstanceOf(ElementNode.class, link.viewOf("Home"));
        var counter = assertInstanceOf(ComponentReference.class, home.children().getFirst());
        assertEquals("lib.ui.Counter", counter.qualifiedName());
        assertEquals(List.of(List.of(new Target.StateSeed("n")), List.of(new Target.Prop("onPress"))),
                counter.arguments().stream().map(Argument::targets).toList());
        assertInstanceOf(LiteralExpression.class, counter.arguments().get(0).value());
        assertInstanceOf(HandlerExpression.class, counter.arguments().get(1).value());
        assertNotNull(link.viewOf("lib.ui.Counter"));
    }

    @Test
    void libraryBuiltWithoutBlueprints_isReportedOnTheUse() throws IOException {
        buildLibrary(false, "Badge", BADGE);

        var result = Compilation.run(processor, classpath(), HOME);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-VIEW-COMPONENT-BLUEPRINT-MISSING"), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("lib.ui.Badge"), result.errors().toString());
    }

    @Test
    void blueprintThatCannotBeRead_isReportedWithTheReason() throws IOException {
        buildLibrary(true, "Badge", BADGE);
        Files.writeString(blueprint("lib.ui.Badge"), "{ not json");

        var result = Compilation.run(processor, classpath(), HOME);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-VIEW-COMPONENT-BLUEPRINT-BROKEN"), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("lib.ui.Badge"), result.errors().toString());
    }

    @Test
    void blueprintThatDoesNotDescribeTheConstructor_isReported() throws IOException {
        buildLibrary(true, "Badge", BADGE);
        var file = blueprint("lib.ui.Badge");
        var unit = assertInstanceOf(ComponentUnit.class, BlueprintCodec.decode(Files.readAllBytes(file)));
        var was = unit.blueprint();
        Files.write(file, BlueprintCodec.encode(new ComponentUnit(new ComponentBlueprint(was.qualifiedName(),
                was.simpleName(), was.sourceFile(), was.isReactive(), was.page(), was.head(), was.state(), was.props(), List.of(),
                was.loaders(), was.queries(), was.rules(), was.constants(), was.functions(), was.widgets(), was.view()))));

        var result = Compilation.run(processor, classpath(), HOME);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("OBS-VIEW-COMPONENT-BLUEPRINT-BROKEN"), result.errors().toString());
        assertTrue(result.errors().getFirst().contains("does not describe the constructor"), result.errors().toString());
    }

    @Test
    void componentOfAnotherModuleWithoutARenderer_isAWarning_andThePageGetsNoCode() throws IOException {
        buildLibrary(true, "Counter", COUNTER);

        Files.delete(library.resolve("lib/ui/Counter$$Renderer.class"));
        Files.delete(library.resolve("lib/ui/Counter$$Renderer.java"));

        var result = Compilation.run(processor, classpath(), HOME_WITH_COUNTER);

        assertEquals(List.of(), result.errors());
        assertEquals(1, result.warnings().size(), result.warnings().toString());
        assertTrue(result.warnings().getFirst().contains("lib.ui.Counter$$Renderer"), result.warnings().toString());
        assertTrue(result.generatedSource("Home$$Renderer").isEmpty());
    }

    @Test
    void blueprintThatTheGeneratorCannotPrint_isAnError_andNotAPageWithoutABundle() throws IOException {
        buildLibrary(true, "Counter", COUNTER);
        var file = blueprint("lib.ui.Counter");
        var unit = assertInstanceOf(ComponentUnit.class, BlueprintCodec.decode(Files.readAllBytes(file)));
        var was = unit.blueprint();
        Files.write(file, BlueprintCodec.encode(new ComponentUnit(new ComponentBlueprint(was.qualifiedName(),
                was.simpleName(), was.sourceFile(), was.isReactive(), was.page(), was.head(),
                List.of(new StateField("n$", new TypeRef.Primitive(PrimitiveKind.INT), null)), was.props(), was.constructors(), was.loaders(), was.queries(), was.rules(), was.constants(), was.functions(), was.widgets(),
                was.view()))));

        var result = Compilation.run(processor, classpath(), HOME_WITH_COUNTER);

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().startsWith("The page Home has no bundle: "), result.errors().getFirst());
        assertTrue(result.errors().getFirst().contains("n$"), result.errors().getFirst());
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void recordOfAnotherModule_isLinkedIntoThePage() throws IOException {
        buildLibrary(true, "Chip", """
                package lib;
                import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
                import ua.danyazero.obsession.api.Text;
                import ua.danyazero.obsession.api.component.ReactiveComponent;
                import ua.danyazero.obsession.api.view.ReactiveView;
                public record Chip(String label, int size) implements ReactiveComponent {
                    public ReactiveView render() { return span(Text.of(label()), Text.of(size)); }
                }
                """);
        buildLibrary(true, "Saving", """
                package lib;
                import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
                import ua.danyazero.obsession.api.Text;
                import ua.danyazero.obsession.api.component.ReactiveComponent;
                import ua.danyazero.obsession.api.view.ReactiveView;
                public record Saving(String label) implements ReactiveComponent {
                    public interface Saver { void save(String label); }
                    void save(Saver saver) { saver.save(label()); }
                    public ReactiveView render() { return button(a -> a.onClick(this::save), Text.of(label)); }
                }
                """);
        var result = Compilation.run(new ObsessionProcessor(), classpath(), """
                import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
                import ua.danyazero.obsession.api.*;
                import ua.danyazero.obsession.api.component.ReactiveComponent;
                import ua.danyazero.obsession.api.view.ReactiveView;
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @State int count;
                    public ReactiveView render() { return div(a -> a.onClick(() -> count++), new lib.Chip("n" + count, 2), new lib.Saving("s" + count)); }
                }
                """);

        assertEquals(List.of(), result.errors());
        assertTrue(result.generatedSource("Home$$Renderer").orElseThrow().contains("new Saving(\"s\" + self.count)"), result.generatedSource("Home$$Renderer").orElseThrow());
        assertTrue(bundleOf(result).contains("u.text(0, () => (\"n\" + $count()));"), bundleOf(result));
        assertTrue(bundleOf(result).contains("label: () => \"s\" + $count(),"), bundleOf(result));
    }

    @Test
    void componentWithStateOfAnotherModule_bringsItsRenderer_andThePageCallsIt() throws IOException {
        buildLibrary(true, "Counter", COUNTER);
        assertTrue(Files.exists(library.resolve("lib/ui/Counter$$Renderer.class")));

        var result = Compilation.run(processor, classpath(), HOME_WITH_COUNTER);

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        var home = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(home.contains("import lib.ui.Counter$$Renderer;"), home);
        assertTrue(home.contains("Counter$$Renderer.render(new Counter(5, (Runnable) Callbacks::none), ctx, Boundary.id(0));"), home);
        assertTrue(result.generatedSource("Counter$$Renderer").isEmpty());
    }

    @Test
    void fieldOfALibraryComponentWithANewType_convertsTheValueOfAParentThatWasNotRebuilt() throws IOException {
        buildLibrary(true, "Half", half("int"));
        buildLibrary(true, "Panel", PANEL);
        var parent = Files.readAllBytes(blueprint("lib.ui.Panel"));

        buildLibrary(true, "Half", half("double"));
        var result = Compilation.run(processor, classpath(), HOME_WITH_PANEL);

        assertArrayEquals(parent, Files.readAllBytes(blueprint("lib.ui.Panel")));
        assertEquals(List.of(), result.errors());
        var home = result.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(home.contains("double x$ = self.done;"), home);
        assertTrue(home.contains("x$ / 2 > 0.4"), home);
    }

    @Test
    void propThatAConstructorOfALibraryDoesNotSet_hasTheCurrentValueOfItsField() throws IOException {
        buildLibrary(true, "Tag", tag("", "none"));
        buildLibrary(true, "Group", GROUP);
        buildLibrary(true, "Tag", tag("", "empty"));
        var plain = Compilation.run(new ObsessionProcessor(), classpath(), HOME_WITH_GROUP);

        buildLibrary(true, "Tag", tag("@State int n;", "empty"));
        var withState = Compilation.run(new ObsessionProcessor(), classpath(), HOME_WITH_GROUP);

        assertEquals(List.of(), plain.errors());
        assertEquals(List.of(), withState.errors());
        var renderer = plain.generatedSource("Home$$Renderer").orElseThrow();
        assertTrue(renderer.contains("String hint$ = \"empty\";"), renderer);
        assertTrue(bundleOf(withState).contains("hint: () => \"empty\","), bundleOf(withState));
    }

    @Test
    void constructorOfALibraryThatChanged_isReportedForAComponentWithAndWithoutState() throws IOException {
        for (var state : List.of("", "@State int n;")) {
            buildLibrary(true, "Tag", tag(state, "none"));
            buildLibrary(true, "Group", GROUP);
            buildLibrary(true, "Tag", tag(state, "none").replace("public Tag(String label) { this.label = label; }",
                    "public Tag(String label) { this.label = label; this.hint = label; }"));

            var result = Compilation.run(new ObsessionProcessor(), classpath(), HOME_WITH_GROUP);

            assertEquals(1, result.errors().size(), result.errors().toString());
            assertTrue(result.errors().getFirst().contains("OBS-LINK-INLINE-PROP-MISSING"), result.errors().toString());
        }
    }

    private static String bundleOf(Compilation result) {
        var name = result.files().stream()
                .filter(it -> it.startsWith("META-INF/obsession/") && it.endsWith(".js"))
                .findFirst().orElseThrow();

        return result.resource(name).orElseThrow();
    }

    private static String tag(String state, String hint) {
        return """
                package lib.ui;
                import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
                import ua.danyazero.obsession.api.State;
                import ua.danyazero.obsession.api.Text;
                import ua.danyazero.obsession.api.component.*;
                import ua.danyazero.obsession.api.view.*;
                public class Tag implements ReactiveComponent {
                    %s
                    public String label;
                    public String hint = "%s";
                    public Tag(String label) { this.label = label; }
                    public Tag(String label, String hint) { this.label = label; this.hint = hint; }
                    public ReactiveView render() { return div(Text.of(label + hint%s)); }
                }
                """.formatted(state, hint, state.isEmpty() ? "" : " + n");
    }

    private static String half(String type) {
        return """
                package lib.ui;
                import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
                import ua.danyazero.obsession.api.Text;
                import ua.danyazero.obsession.api.component.*;
                import ua.danyazero.obsession.api.view.*;
                public class Half implements ReactiveComponent {
                    public %s x;
                    public Half(int x) { this.x = x; }
                    public ReactiveView render() { return div(Text.of(x / 2 > 0.4 ? "yes" : "no")); }
                }
                """.formatted(type);
    }

    private Path blueprint(String qualifiedName) {
        return library.resolve(BlueprintCodec.path(qualifiedName));
    }

    private static Path jar(Path directory) throws IOException {
        var jar = Files.createTempFile("library", ".jar");
        try (var out = new JarOutputStream(Files.newOutputStream(jar)); var files = Files.walk(directory)) {
            for (var file : files.filter(Files::isRegularFile).filter(it -> !it.toString().endsWith(".java")).toList()) {
                out.putNextEntry(new JarEntry(directory.relativize(file).toString().replace(File.separatorChar, '/')));
                out.write(Files.readAllBytes(file));
                out.closeEntry();
            }
        }

        return jar;
    }

    private List<String> classpath() {
        return List.of("-classpath", library + File.pathSeparator + System.getProperty("java.class.path"));
    }

    private void buildLibrary(boolean emit, String name, String code) throws IOException {
        var source = Files.createDirectories(library.resolve("src")).resolve(name + ".java");
        Files.writeString(source, code);

        var arguments = new ArrayList<>(List.of("-d", library.toString(), "-proc:full"));
        arguments.addAll(classpath());
        if (emit) arguments.add("-Aobsession.emit=true");

        var compiler = ToolProvider.getSystemJavaCompiler();
        var files = compiler.getStandardFileManager(null, null, null).getJavaFileObjects(source);
        var task = compiler.getTask(null, null, null, arguments, null, files);
        task.setProcessors(List.of(new ObsessionProcessor()));
        assertTrue(task.call());
    }
}
