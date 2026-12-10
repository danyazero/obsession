package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class JsWriterTest {

    @Test
    void block_indentsItsLinesByTwoSpaces() {
        var js = new JsWriter()
                .open("const U_k3f9a = (u, p, s) => {")
                .line("const $count = _s(s.count);")
                .open("_l(e0, \"click\", () => {")
                .line("$count($count() + 1);")
                .close("}, true);")
                .close("};")
                .finish();

        assertEquals("""
                const U_k3f9a = (u, p, s) => {
                  const $count = _s(s.count);
                  _l(e0, "click", () => {
                    $count($count() + 1);
                  }, true);
                };
                """, js);
    }

    @Test
    void parts_ofOneLine_getTheIndentOneTime() {
        var js = new JsWriter().open("{").write("a").write("(").write("b").line(");").close("}").finish();

        assertEquals("{\n  a(b);\n}\n", js);
    }

    @Test
    void emptyLine_hasNoIndent() {
        var js = new JsWriter().open("{").line("a;").newLine().line("b;").close("}").finish();

        assertEquals("{\n  a;\n\n  b;\n}\n", js);
    }

    @Test
    void finish_endsTheLastLine() {
        assertEquals("_go(D_k3f9a, U_k3f9a);\n", new JsWriter().write("_go(D_k3f9a, U_k3f9a);").finish());
    }

    @Test
    void finish_ofNothing_isEmpty() {
        assertEquals("", new JsWriter().finish());
    }

    @Test
    void lineAndColumn_startAtZero_andCountTheIndent() {
        var js = new JsWriter();
        assertEquals(0, js.line());
        assertEquals(0, js.column());

        js.open("{").write("a");

        assertEquals(1, js.line());
        assertEquals(3, js.column());
    }

    @Test
    void column_countsUtf16CodeUnits_likeASourceMap() {
        var js = new JsWriter().write("\"😀\"");

        assertEquals(4, js.column());
    }

    @Test
    void textWithALineBreak_isRejected() {
        for (var text : new String[] {"a\nb", "a\rb", "a\u2028b", "a\u2029b"}) {
            assertThrows(IllegalArgumentException.class, () -> new JsWriter().write(text), text);
        }
    }

    @Test
    void next_closesABlock_andOpensTheNextOnTheSameLine() {
        var js = new JsWriter()
                .open("try {")
                .line("a();")
                .next("} finally {")
                .line("b();")
                .close("}")
                .finish();

        assertEquals("""
                try {
                  a();
                } finally {
                  b();
                }
                """, js);
    }

    @Test
    void dedent_endsABlock_andTheTextStartsTheLineOfItsEnd() {
        var js = new JsWriter()
                .open("if (a$) {")
                .line("b();")
                .dedent()
                .write("} else if (c$")
                .open(") {")
                .line("d();")
                .close("}");

        assertEquals("""
                if (a$) {
                  b();
                } else if (c$) {
                  d();
                }
                """, js.finish());
    }

    @Test
    void dedentWithoutOpen_isRejected() {
        assertThrows(IllegalStateException.class, () -> new JsWriter().dedent());
    }

    @Test
    void text_isWhatIsWritten_withoutALineBreakAtTheEnd() {
        assertEquals("a$ + 1", new JsWriter().write("a$").write(" + 1").text());
    }

    @Test
    void closeWithoutOpen_isRejected() {
        assertThrows(IllegalStateException.class, () -> new JsWriter().close("}"));
    }

    @Test
    void finish_withAnOpenBlock_isRejected() {
        assertThrows(IllegalStateException.class, () -> new JsWriter().open("{").finish());
    }

    static List<Arguments> stringArguments = List.of(
            argumentSet("plain", "Tasks", "\"Tasks\""),
            argumentSet("quote and backslash", "a\"b\\c", "\"a\\\"b\\\\c\""),
            argumentSet("line breaks and a tab", "a\nb\r\tc", "\"a\\nb\\r\\tc\""),
            argumentSet("other control character", "a\u0001b", "\"a\\u0001b\""),
            argumentSet("separators of lines", "a\u2028b\u2029c", "\"a\\u2028b\\u2029c\""),
            argumentSet("text that is not ASCII stays", "Привіт 👋", "\"Привіт 👋\""),
            argumentSet("lone surrogates", "a\ud83d b\udc4b", "\"a\\ud83d b\\udc4b\"")
    );

    @ParameterizedTest
    @FieldSource("stringArguments")
    void string_hasTheEscapesOfJson(String value, String expected) {
        assertEquals(expected, JsWriter.string(value));
    }
}
