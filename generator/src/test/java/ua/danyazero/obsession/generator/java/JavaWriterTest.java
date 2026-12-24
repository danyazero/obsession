package ua.danyazero.obsession.generator.java;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.blueprint.type.WildcardBound;

import static org.junit.jupiter.api.Assertions.*;

public class JavaWriterTest {

    @Test
    void file_hasThePackage_theImports_theConstants_andTheBody() {
        var java = new JavaWriter(ClassName.renderer("app.Home"));
        var context = java.type("ua.danyazero.obsession.runtime.RenderContext");
        var constant = java.constant("byte[]", java.type("ua.danyazero.obsession.runtime.Html") + ".bytes(" + JavaWriter.string("<div>") + ")");
        java.open("public static void render(" + java.type("app.Home") + " self, " + context + " ctx) throws " + java.type("java.io.IOException") + " {")
                .line("ctx.write(" + constant + ");")
                .close("}");

        assertEquals("""
                package app;

                import java.io.IOException;
                import ua.danyazero.obsession.runtime.Html;
                import ua.danyazero.obsession.runtime.RenderContext;

                public final class Home$$Renderer {

                    private static final byte[] C0 = Html.bytes("<div>");

                    private Home$$Renderer() { }

                    public static void render(Home self, RenderContext ctx) throws IOException {
                        ctx.write(C0);
                    }
                }
                """, java.finish());
    }

    @Test
    void reopen_closesABlock_andOpensTheNextOneAtTheSameDepth() {
        var java = new JavaWriter(ClassName.renderer("Home"));
        java.open("void render() {")
                .open("if (a) {")
                .line("x();")
                .reopen("} else {")
                .line("y();")
                .close("}")
                .close("}");

        assertTrue(java.finish().contains("""
                    void render() {
                        if (a) {
                            x();
                        } else {
                            y();
                        }
                    }
                """));
    }

    @Test
    void classWithoutImportsAndConstants_inTheUnnamedPackage() {
        assertEquals("""
                public final class Counter$$Renderer {

                    private Counter$$Renderer() { }
                }
                """, new JavaWriter(ClassName.renderer("Counter")).finish());
    }

    @Test
    void classThatImplementsAnInterface_hasAPublicConstructor() {
        var java = new JavaWriter(ClassName.page("app.Home")).implement("ua.danyazero.obsession.runtime.PageShell");

        assertEquals("""
                package app;

                import ua.danyazero.obsession.runtime.PageShell;

                public final class Home$$Page implements PageShell {

                    public Home$$Page() { }
                }
                """, java.finish());
    }

    @Test
    void constants_areNumberedInTheOrderOfTheCalls() {
        var java = new JavaWriter(ClassName.renderer("app.Home"));

        assertEquals("C0", java.constant("int", "1"));
        assertEquals("C1", java.constant("int", "1"));
    }

    @Test
    void typeOfTheSamePackageOrOfJavaLang_isNotImported() {
        var java = new JavaWriter(ClassName.renderer("app.Home"));

        assertEquals("Panel", java.type("app.Panel"));
        assertEquals("String", java.type("java.lang.String"));
        assertFalse(java.finish().contains("import"));
    }

    @Test
    void secondTypeWithTheSameSimpleName_isWrittenQualified() {
        var java = new JavaWriter(ClassName.renderer("app.Home"));

        assertEquals("Panel", java.type("app.Panel"));
        assertEquals("lib.Panel", java.type("lib.Panel"));
        assertEquals("Panel", java.type("app.Panel"));
        assertFalse(java.finish().contains("import lib.Panel"));
    }

    @Test
    void typeWithTheSimpleNameOfTheClass_isWrittenQualified() {
        var java = new JavaWriter(ClassName.renderer("app.Home"));

        assertEquals("lib.Home$$Renderer", java.type("lib.Home$$Renderer"));
    }

    @Test
    void typeWithArguments_andArray_importEachTypeInThem() {
        var java = new JavaWriter(ClassName.renderer("app.Home"));

        assertEquals("Map<String, List<? extends Tag>>",
                java.type(TypeRef.declared("java.util", "Map", TypeRef.declared("java.lang", "String"), TypeRef.declared("java.util", "List", new TypeRef.Wildcard(WildcardBound.EXTENDS, TypeRef.declared("app.model", "Tag"))))));
        assertEquals("Comparator<? super Tag>", java.type(TypeRef.declared("java.util", "Comparator", new TypeRef.Wildcard(WildcardBound.SUPER, TypeRef.declared("app.model", "Tag")))));
        assertEquals("Class<?>", java.type(TypeRef.declared("java.lang", "Class", new TypeRef.Wildcard(WildcardBound.EXTENDS, TypeRef.OBJECT))));
        assertEquals("Tag[]", java.type(new TypeRef.Array(TypeRef.declared("app.model", "Tag"))));

        var file = java.finish();
        assertTrue(file.contains("import app.model.Tag;\nimport java.util.Comparator;\nimport java.util.List;\nimport java.util.Map;\n"), file);
    }

    @Test
    void nestedTypeInTheUnnamedPackage_isWrittenAsItIs_becauseJavaCannotImportIt() {
        var java = new JavaWriter(ClassName.renderer("Home"));

        assertEquals("Home.Item", java.type("Home.Item"));
        assertFalse(java.finish().contains("import"));
    }

    @Test
    void typeWithoutAPackage_isWrittenAsItIs() {
        assertEquals("int", new JavaWriter(ClassName.renderer("app.Home")).type("int"));
    }

    @Test
    void nestedType_isImportedByItsQualifiedName_onlyFromAPackage() {
        var java = new JavaWriter(ClassName.renderer("app.Home"));

        assertEquals("Item", java.type(TypeRef.declared("app.model", "Task.Item")));
        assertEquals("Task.Item", java.type(TypeRef.declared("", "Task.Item")));
        assertTrue(java.finish().contains("import app.model.Task.Item;"));
    }

    @Test
    void string_escapesQuotesBackslashesAndControlCharacters() {
        assertEquals("\"a\\\"b\\\\c\\nd\\re\\tf\\000g\"", JavaWriter.string("a\"b\\c\nd\re\tf\0g"));
    }

    @Test
    void string_writesNonAsciiAsUnicodeEscapes() {
        assertEquals("\"\\u0457 \\ud83d\\ude00\"", JavaWriter.string("ї 😀"));
    }

    @Test
    void textWithALineBreak_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> new JavaWriter(ClassName.renderer("app.Home")).write("a\nb"));
    }

    @Test
    void openAndClose_mustAgree() {
        assertThrows(IllegalStateException.class, () -> new JavaWriter(ClassName.renderer("app.Home")).close("}"));
        assertThrows(IllegalStateException.class, () -> new JavaWriter(ClassName.renderer("app.Home")).open("{").finish());
    }

    @Test
    void codeOnSeveralLines_losesTheIndentOfItsSource_andKeepsTheRest() {
        var java = new JavaWriter(ClassName.actions("app.Home"));
        java.open("void save() {")
                .code("items.forEach(it -> {\n            repo.save(it);\n\n        });")
                .newLine()
                .close("}");

        assertTrue(java.finish().contains("""
                    void save() {
                        items.forEach(it -> {
                            repo.save(it);

                        });
                    }
                """));
    }

    @Test
    void codeOnSeveralLines_keepsTheTextOfATextBlock() {
        var java = new JavaWriter(ClassName.actions("app.Home"));
        java.open("void save() {")
                .code("repo.save(\"\"\"\r\n          a\r\n            b\r\n          \"\"\");")
                .newLine()
                .close("}");

        assertTrue(java.finish().contains("""
                        repo.save(\"""
                        a
                          b
                        \""");
                """));
    }
}
