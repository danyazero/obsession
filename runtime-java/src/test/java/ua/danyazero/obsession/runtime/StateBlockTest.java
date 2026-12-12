package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

public class StateBlockTest {

    private static final StateCodec CODEC = (value, out) -> out.write(json(value).getBytes(StandardCharsets.UTF_8));

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final RenderContext ctx = new RenderContext(bytes, new Dependencies() {
        @Override
        public <T> T get(Class<T> type) {
            return null;
        }
    });

    @Test
    void withoutRecords_thereIsNoBlock() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> { });
        ctx.close();
        bytes.reset();

        ctx.stateBlock(CODEC);

        assertEquals("", html());
    }

    @Test
    void records_areKeyedByRef_andAnEmptyPartIsLeftOut() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.prop("title", "Hi"));
        ctx.open(Boundary.id(0), "h77c1", s -> s.state("open", true));
        ctx.open(Boundary.id(1), "m4c8e", s -> {
            s.state("count", 3);
            s.prop("step", 2);
        });
        ctx.close();
        ctx.close();
        ctx.close();
        bytes.reset();

        ctx.stateBlock(CODEC);

        assertEquals(
                "<script type=\"application/json\" id=\"o:state\">"
                + "{\"0\":{\"p\":{\"title\":\"Hi\"}},\"1\":{\"s\":{\"open\":true}},\"2\":{\"s\":{\"count\":3},\"p\":{\"step\":2}}}"
                + "</script>",
                html()
        );
    }

    @Test
    void lessThan_isEscaped_soAStringCannotCloseTheScript() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.state("html", "</script><!--"));
        ctx.close();
        bytes.reset();

        ctx.stateBlock(CODEC);

        assertEquals(
                "<script type=\"application/json\" id=\"o:state\">{\"0\":{\"s\":{\"html\":\"\\u003c/script>\\u003c!--\"}}}</script>",
                html()
        );
    }

    @Test
    void lessThan_isEscaped_whenTheCodecWritesOneByteAtATime() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.state("html", "</script>"));
        ctx.close();
        bytes.reset();

        ctx.stateBlock((value, out) -> {
            for (var b : json(value).getBytes(StandardCharsets.UTF_8)) out.write(b);
        });

        assertEquals(
                "<script type=\"application/json\" id=\"o:state\">{\"0\":{\"s\":{\"html\":\"\\u003c/script>\"}}}</script>",
                html()
        );
    }

    @Test
    void lessThan_isEscapedAtEveryPlaceOfAWrite() throws IOException {
        for (int at = 0; at < 24; at++) {
            var text = "ļ".repeat(at % 3) + "a".repeat(at) + "<" + "ļb".repeat(9);
            var json = ("..." + text + "...").getBytes(StandardCharsets.UTF_8);
            var page = new ByteArrayOutputStream();
            var context = new RenderContext(page, null);
            context.open(Boundary.id(0), "k3f9a", s -> s.state("text", text));
            context.close();
            page.reset();

            context.stateBlock((value, out) -> out.write(json, 3, json.length - 6));
            context.end();

            assertEquals("<script type=\"application/json\" id=\"o:state\">" + text.replace("<", "\\u003c") + "</script>",
                    page.toString(StandardCharsets.UTF_8));
        }
    }

    @Test
    void textBeyondAscii_isWrittenAsTheCodecGivesIt() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.state("name", "Ünï 😀<"));
        ctx.close();
        bytes.reset();

        ctx.stateBlock(CODEC);

        assertEquals(
                "<script type=\"application/json\" id=\"o:state\">{\"0\":{\"s\":{\"name\":\"Ünï 😀\\u003c\"}}}</script>",
                html()
        );
    }

    @Test
    void codecThatFails_leavesNoPartOfTheBlock() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.state("count", 1));
        ctx.close();
        bytes.reset();

        var thrown = assertThrows(IllegalStateException.class, () -> ctx.stateBlock((value, out) -> {
            out.write("{\"0\":".getBytes(StandardCharsets.UTF_8));
            throw new IllegalStateException("cannot write");
        }));
        ctx.fail(thrown, CODEC);
        var html = html();

        assertFalse(html.contains("o:state"), html);
        assertTrue(html.startsWith("<script type=\"application/json\" id=\"o:failure\">"), html);
    }

    @Test
    void blockInsideAnOpenBoundary_isRejected() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.state("count", 1));

        assertThrows(IllegalStateException.class, () -> ctx.stateBlock(CODEC));
    }

    private String html() throws IOException {
        ctx.end();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static String json(Object value) {
        return switch (value) {
            case null -> "null";
            case String text -> '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
            case Number number -> number.toString();
            case Boolean bool -> bool.toString();
            case List<?> list -> list.stream()
                    .map(StateBlockTest::json)
                    .collect(Collectors.joining(",", "[", "]"));
            case Map<?, ?> map -> map.entrySet().stream()
                    .map(entry -> json(String.valueOf(entry.getKey())) + ":" + json(entry.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
            default -> throw new IllegalArgumentException("The test codec does not know " + value.getClass());
        };
    }
}
