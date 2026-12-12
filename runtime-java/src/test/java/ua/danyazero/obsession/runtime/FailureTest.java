package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.api.action.ErrorDetails;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

public class FailureTest {

    private static final StateCodec CODEC = (value, out) -> out.write(json(value).getBytes(StandardCharsets.UTF_8));
    private static final String RECORD = "<script type=\"application/json\" id=\"o:failure\">";
    private static final String PAGE = "<template id=\"o:failure-page\">";

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final RenderContext ctx = context(bytes);
    private final Logger logger = Logger.getLogger(RenderContext.class.getName());
    private final List<LogRecord> logged = new ArrayList<>();
    private final Handler handler = new Handler() {
        @Override
        public void publish(LogRecord record) {
            logged.add(record);
        }

        @Override
        public void flush() { }

        @Override
        public void close() { }
    };

    @BeforeEach
    void listen() {
        logger.addHandler(handler);
        logger.setUseParentHandlers(false);
    }

    @AfterEach
    void stopListening() {
        logger.removeHandler(handler);
        logger.setUseParentHandlers(true);
    }

    @Test
    void failure_closesTheOpenMarkup_thenWritesTheRecordAndTheDefaultPage() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.state("count", 1));
        ctx.write(Html.bytes("<main>"));
        ctx.push(Html.bytes("</main>"));
        ctx.open(Boundary.id(1), "h77c1", s -> { });
        ctx.write(Html.bytes("<p>"));

        var id = ctx.fail(new IllegalStateException("no tasks"), CODEC);

        assertEquals("<!--$k3f9a id=0 ref=0--><main><!--$h77c1 id=1--><!--/--></main><!--/-->"
                     + RECORD + "{\"id\":\"" + id + "\",\"types\":[\"java.lang.IllegalStateException\","
                     + "\"java.lang.RuntimeException\",\"java.lang.Exception\",\"java.lang.Throwable\"]}</script>"
                     + PAGE + "<main><h1>The page cannot be shown</h1>"
                     + "<p>An error occurred on the server. Incident: <code>" + id + "</code></p>"
                     + "<p><a href=\"\">Load the page again</a></p></main></template>", html());
    }

    @Test
    void failure_isLoggedAsAnError_withTheIncidentId_andTheException() throws IOException {
        var exception = new IllegalStateException("no tasks");

        var id = ctx.fail(exception, CODEC);

        assertEquals(1, logged.size());
        assertEquals(Level.SEVERE, logged.getFirst().getLevel());
        assertTrue(logged.getFirst().getMessage().contains(id), logged.getFirst().getMessage());
        assertSame(exception, logged.getFirst().getThrown());
    }

    @Test
    void eachFailure_getsAnIncidentIdOfItsOwn() throws IOException {
        var first = ctx.fail(new IllegalStateException(), CODEC);
        var second = ctx.fail(new IllegalStateException(), CODEC);

        assertNotEquals(first, second);
    }

    @Test
    void types_areTheQualifiedNamesOfTheClassAndOfItsSuperclasses() {
        assertEquals(List.of(
                "ua.danyazero.obsession.runtime.FailureTest$NotFound",
                "java.lang.RuntimeException",
                "java.lang.Exception",
                "java.lang.Throwable"
        ), FailureRecord.types(new NotFound("x")));
    }

    @Test
    void exceptionWithDetails_givesThemToTheRecord_andALessThanIsEscaped() throws IOException {
        ctx.fail(new NotFound("</script>"), CODEC);

        assertTrue(html().contains(",\"details\":\"\\u003c/script>\"}</script>"), html());
        assertEquals(List.of(Level.SEVERE), logged.stream().map(LogRecord::getLevel).toList());
    }

    @Test
    void detailsThatTheCodecCannotWrite_areNotInTheRecord_andAWarningIsLogged() throws IOException {
        ctx.fail(new NotFound(new Object()), CODEC);

        assertFalse(html().contains("details"), html());
        assertTrue(html().contains("\"types\":[\"ua.danyazero.obsession.runtime.FailureTest$NotFound\""), html());
        assertEquals(List.of(Level.SEVERE, Level.WARNING), logged.stream().map(LogRecord::getLevel).toList());
    }

    @Test
    void detailsThatFailToBeRead_areNotInTheRecord_andAWarningIsLogged() throws IOException {
        ctx.fail(new BrokenDetails(), CODEC);

        assertFalse(html().contains("details"), html());
        assertEquals(Level.WARNING, logged.getLast().getLevel());
        assertInstanceOf(UnsupportedOperationException.class, logged.getLast().getThrown());
    }

    @Test
    void failure_leavesNoOpenBoundary_soTheDocumentCanEnd() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> { });
        ctx.push(Html.bytes("</main>"));

        ctx.fail(new IllegalStateException(), CODEC);

        assertEquals(0, ctx.depth());
        assertDoesNotThrow(ctx::end);
    }

    @Test
    void failureOfAWriteToTheStream_isThrownAgain_andNoIncidentIsLogged() throws IOException {
        var broken = new IOException("Broken pipe");
        var ctx = context(new BrokenStream(broken, false));
        ctx.write(Html.bytes("<main>"));

        var thrown = assertThrows(IOException.class, () -> ctx.open(Boundary.id(0)));

        assertSame(broken, thrown);
        assertSame(broken, assertThrows(IOException.class, () -> ctx.fail(thrown, CODEC)));
        assertTrue(logged.isEmpty());
    }

    @Test
    void otherExceptionAfterAFailedFlush_isSuppressedByTheFailureOfTheStream() {
        var broken = new IOException("Broken pipe");
        var ctx = context(new BrokenStream(broken, true));
        assertThrows(IOException.class, ctx::flush);
        var other = new IllegalStateException("no tasks");

        var thrown = assertThrows(IOException.class, () -> ctx.fail(other, CODEC));

        assertSame(broken, thrown);
        assertArrayEquals(new Throwable[] { other }, thrown.getSuppressed());
        assertTrue(logged.isEmpty());
    }

    private static RenderContext context(OutputStream out) {
        return new RenderContext(out, new Dependencies() {
            @Override
            public <T> T get(Class<T> type) {
                return null;
            }
        });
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
            case List<?> list -> list.stream()
                    .map(FailureTest::json)
                    .collect(Collectors.joining(",", "[", "]"));
            case Map<?, ?> map -> map.entrySet().stream()
                    .map(entry -> json(String.valueOf(entry.getKey())) + ":" + json(entry.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
            default -> throw new IllegalArgumentException("The test codec does not know " + value.getClass());
        };
    }

    private static final class BrokenStream extends OutputStream {
        private final IOException failure;
        private final boolean onFlushOnly;

        BrokenStream(IOException failure, boolean onFlushOnly) {
            this.failure = failure;
            this.onFlushOnly = onFlushOnly;
        }

        @Override
        public void write(int b) throws IOException {
            if (!onFlushOnly) throw failure;
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            if (!onFlushOnly) throw failure;
        }

        @Override
        public void flush() throws IOException {
            throw failure;
        }
    }

    private static final class NotFound extends RuntimeException implements ErrorDetails<Object> {
        private final Object details;

        NotFound(Object details) {
            this.details = details;
        }

        @Override
        public Object details() {
            return details;
        }
    }

    private static final class BrokenDetails extends RuntimeException implements ErrorDetails<String> {
        @Override
        public String details() {
            throw new UnsupportedOperationException("no details");
        }
    }
}
