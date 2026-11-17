package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
    void closeWithoutOpen_isRejected() {
        assertThrows(IllegalStateException.class, () -> new JsWriter().close("}"));
    }

    @Test
    void finish_withAnOpenBlock_isRejected() {
        assertThrows(IllegalStateException.class, () -> new JsWriter().open("{").finish());
    }
}
