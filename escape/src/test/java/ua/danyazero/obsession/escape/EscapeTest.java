package ua.danyazero.obsession.escape;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

public class EscapeTest {

    @Test
    void text_escapesAmpersandAndLessThan() throws IOException {
        assertEquals("a &amp; b &lt;i>", run(Escape::text, "a & b <i>"));
    }

    @Test
    void text_keepsQuotesAndOtherCharacters() throws IOException {
        assertEquals("\"it's\" > ok ✓", run(Escape::text, "\"it's\" > ok ✓"));
    }

    @Test
    void text_ofAnEmptyValue_writesNothing() throws IOException {
        assertEquals("", run(Escape::text, ""));
    }

    @Test
    void text_escapesEachCharacterOneTime() throws IOException {
        assertEquals("&amp;amp;", run(Escape::text, "&amp;"));
    }

    @Test
    void attribute_escapesAmpersandQuoteAndLessThan() throws IOException {
        assertEquals("&quot;a&quot; &amp; &lt;b>", run(Escape::attribute, "\"a\" & <b>"));
    }

    @Test
    void attribute_keepsSingleQuotes() throws IOException {
        assertEquals("it's", run(Escape::attribute, "it's"));
    }

    @Test
    void style_writesAnEscapedAttributeValue() throws IOException {
        assertEquals("url(&quot;a.png&quot;)", run(Escape::style, "url(\"a.png\")"));
    }

    @Test
    void style_keepsALessThanThatDoesNotCloseATag() throws IOException {
        assertEquals("a &lt; b", run(Escape::style, "a < b"));
    }

    @Test
    void style_rejectsCharactersThatLeaveTheDeclaration() {
        for (var value : new String[] {"red; color: blue", "a{", "}", "x</style>"}) {
            var thrown = assertThrows(IllegalArgumentException.class, () -> run(Escape::style, value));
            assertTrue(thrown.getMessage().contains(value), thrown.getMessage());
        }
    }

    @Test
    void style_writesNothingWhenItRejects() {
        var out = new StringBuilder();

        assertThrows(IllegalArgumentException.class, () -> Escape.style("ok;", out));
        assertEquals("", out.toString());
    }

    @Test
    void key_keepsLettersDigitsAndSafePunctuation() throws IOException {
        assertEquals("Task_42.v2:a", run(Escape::key, "Task_42.v2:a"));
    }

    @Test
    void key_writesEveryOtherCharacterAsTildeAndFourHexDigits() throws IOException {
        assertEquals("a~0020b~003dc~002dd~003e~0021", run(Escape::key, "a b=c-d>!"));
    }

    @Test
    void key_escapesTheTildeItself() throws IOException {
        assertEquals("~007e0041", run(Escape::key, "~0041"));
    }

    @Test
    void key_writesOneEscapeForEachUtf16CodeUnit() throws IOException {
        assertEquals("~0457~d83d~de00", run(Escape::key, "ї😀"));
    }

    @Test
    void key_neverWritesTheCloseOfAComment() throws IOException {
        var key = run(Escape::key, "--> <!-- --!>");

        assertFalse(key.contains("-") || key.contains(">") || key.contains("<") || key.contains(" "), key);
    }

    @Test
    void json_escapesOnlyLessThan() throws IOException {
        assertEquals("{\"a\":\"\\u003c/script>&\\\"\"}", run(Escape::json, "{\"a\":\"</script>&\\\"\"}"));
    }

    @Test
    void json_stopsACommentFromOpening() throws IOException {
        assertEquals("\"\\u003c!--\"", run(Escape::json, "\"<!--\""));
    }

    @Test
    void escape_writesToTheGivenOutputAfterWhatIsThere() throws IOException {
        var out = new StringBuilder("<p>");
        Escape.text("a<b", out);

        assertEquals("<p>a&lt;b", out.toString());
    }

    interface Function {
        void write(CharSequence value, Appendable out) throws IOException;
    }

    private static String run(Function function, String value) throws IOException {
        var out = new StringBuilder();
        function.write(value, out);

        return out.toString();
    }
}
