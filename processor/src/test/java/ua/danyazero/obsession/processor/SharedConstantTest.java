package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class SharedConstantTest {

    private static final String SHOP = """
            package lib;
            import ua.danyazero.obsession.api.list.ReactiveList;
            public class Shop {
                public record Item(int id, String name) { }
                public record Options(String title, int limit) { }
                public static final Options OPTIONS = new Options("Sale", Integer.parseInt("3"));
                public static final ReactiveList<Item> ITEMS = ReactiveList.of(new Item(1, "Tea"));
                public static final String TITLE = "Shop".toUpperCase();
            }
            """;

    private static final String BADGE = """
            package parts;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.view.*;
            import lib.Shop;
            public class Badge implements ReactiveComponent {
                public static final Integer STEP = Integer.valueOf(7);
                public static final Integer START = Integer.valueOf(2);
                public Shop.Options options;
                @State int n = START;
                public Badge(Shop.Options options) { this.options = options; }
                public ReactiveView render() {
                    return div(it -> it.onClick(() -> n += STEP), Text.of(options.title() + n));
                }
            }
            """;

    private static final String MARK = """
            package parts;
            import ua.danyazero.obsession.api.Text;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.elements.StaticElements;
            import ua.danyazero.obsession.api.view.*;
            public class Mark implements StaticComponent {
                public static final String MARK = "mark".strip();
                public StaticView render() { return StaticElements.p(Text.of(MARK)); }
            }
            """;

    private static final String HOME = """
            package app;
            import static ua.danyazero.obsession.api.elements.HeadElements.*;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;
            import lib.Shop;
            @Page(path = "/")
            class Home implements ReactiveComponent {
                @State ReactiveList<Shop.Item> items = Shop.ITEMS;
                @State boolean open;
                @State String title = "";
                @Head HeadView head() { return headOf(title(Shop.TITLE)); }
                public ReactiveView render() {
                    return div(
                            div(it -> it.onClick(() -> title = Shop.OPTIONS.title()), Text.of("t" + title)),
                            items.where(i -> i.id() < Shop.OPTIONS.limit()).each(Shop.Item::id, i -> div(Text.of(i.get().name()))),
                            new parts.Mark(),
                            open ? new parts.Badge(Shop.OPTIONS) : null);
                }
            }
            """;

    private static final List<Arguments> REFUSED = List.of(
            argumentSet("field that is not final", "public static Integer N = Integer.valueOf(1);", "Static field 'N' cannot be read here. A component's code is compiled"),
            argumentSet("type that does not go to the browser", "public static final java.util.Locale N = java.util.Locale.ROOT;", "Static field 'N' cannot be read here. A component's code is compiled"),
            argumentSet("field that is not public", "static final Integer N = Integer.valueOf(1);", "Static field 'N' cannot be read here, because the field or its class app.Limits is not public")
    );

    @Test
    void constantsOfThreePackages_areReadByThePageThatIsInAnotherPackage() {
        var result = Compilation.runAndCompile(new ObsessionProcessor(), Map.of(
                "lib/Shop", SHOP, "parts/Badge", BADGE, "parts/Mark", MARK, "app/Home", HOME));

        assertEquals(List.of(), result.errors());
        assertEquals(List.of(), result.warnings());
        assertTrue(result.files().contains("app.Home$$Page.class"), result.files().toString());

        var shell = result.generatedSource("app.Home$$Page").orElseThrow();
        assertTrue(shell.contains("""
                            ctx.constant("lib.Shop#ITEMS", C0);
                            ctx.constant("lib.Shop#OPTIONS", C1);
                            ctx.constant("parts.Badge#START", C2);
                            ctx.constant("parts.Badge#STEP", C3);
                            ctx.constant("parts.Mark#MARK", C4);
                            ctx.stateBlock(codec);
                """), shell);
        assertTrue(shell.contains(" = Shop.TITLE;\n"), shell);
        assertFalse(shell.contains("lib.Shop#TITLE"), shell);
    }

    @Test
    void constant_isReadInEachPlaceOfTheBrowserCode() {
        var result = Compilation.runAndCompile(new ObsessionProcessor(), Map.of(
                "lib/Shop", SHOP, "parts/Badge", BADGE, "parts/Mark", MARK, "app/Home", HOME));

        var file = result.files().stream().filter(it -> it.endsWith(".js")).findFirst().orElseThrow();
        var bundle = result.resource(file).orElseThrow();
        assertTrue(bundle.contains("$title(nonNull(u.constant(\"lib.Shop#OPTIONS\")).title);"), bundle);
        assertTrue(bundle.contains("where((i$) => i$.id < nonNull(u.constant(\"lib.Shop#OPTIONS\")).limit)"), bundle);
        assertTrue(bundle.contains("options: () => u.constant(\"lib.Shop#OPTIONS\"),"), bundle);
        assertTrue(bundle.contains("text(e1, u.constant(\"parts.Mark#MARK\"));"), bundle);
        assertTrue(bundle.contains("(z, u) => ({ n: nonNull(u.constant(\"parts.Badge#START\")), ...z })"), bundle);
        assertFalse(bundle.contains("lib.Shop#TITLE"), bundle);
    }

    @ParameterizedTest
    @FieldSource("REFUSED")
    void fieldThatIsNotASharedConstant_isAnError(String field, String message) {
        var result = Compilation.run(new ObsessionProcessor(), """
                package app;
                import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
                import ua.danyazero.obsession.api.*;
                import ua.danyazero.obsession.api.component.*;
                import ua.danyazero.obsession.api.view.*;
                @Page(path = "/")
                class Home implements ReactiveComponent {
                    @State String text = "";
                    public ReactiveView render() { return div(it -> it.onClick(() -> { var n = Limits.N; text = ""; }), Text.of(text)); }
                }
                """, """
                package app;
                class Limits {
                    %s
                }
                """.formatted(field));

        assertEquals(1, result.errors().size(), result.errors().toString());
        assertTrue(result.errors().getFirst().contains(message), result.errors().getFirst());
    }
}
