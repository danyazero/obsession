package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.api.action.ErrorDetails;
import ua.danyazero.obsession.api.query.Query;
import ua.danyazero.obsession.api.query.QueryResult;
import ua.danyazero.obsession.api.query.ServerQuery;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

public class QueryRunTest {

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final RenderContext ctx = new RenderContext(bytes, null);
    private final Query<Object> found = Query.of((String text) -> text);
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
    void value_isTheDataOfTheQuery_andGoesToTheStateBlock() throws IOException {
        run(() -> List.of("Milk"));

        assertEquals(List.of("Milk"), found.data());
        assertEquals("{\"0\":{\"q\":{\"found\":{\"value\":[\"Milk\"]}}}}", block());
        assertTrue(logged.isEmpty());
    }

    @Test
    void nullOfTheService_isAValue_soTheBrowserDoesNotAskAgain() throws IOException {
        run(() -> null);

        assertNull(found.data());
        assertEquals("{\"0\":{\"q\":{\"found\":{\"value\":null}}}}", block());
    }

    @Test
    void disabledQuery_isNotCalled_hasNoData_andNoRecord() throws IOException {
        ctx.query("app.Search.found", found, () -> false, () -> fail("The service is called"));

        assertNull(found.data());
        ctx.open(Boundary.id(0), "k3f9a", s -> s.query("found", found));
        ctx.close();
        ctx.stateBlock(TestCodec.JSON);
        ctx.end();
        assertEquals("<!--$k3f9a id=0--><!--/-->", bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void exceptionInTheCondition_isAFailureOfTheQuery_asInTheBrowser() {
        var exception = new NullPointerException("user");
        ctx.query("app.Search.found", found, () -> { throw exception; }, () -> fail("The service is called"));

        assertNull(found.data());
        assertEquals("user", QueryStatus.errorOf(found));
        assertSame(exception, logged.getFirst().getThrown());
    }

    @Test
    void statusOfAQueryThatDidNotFail_isIdle() {
        run(() -> "Milk");

        assertFalse(QueryStatus.isFailed(found));
        assertNull(QueryStatus.errorOf(found));
        assertFalse(QueryStatus.failedWith(found, "java.lang.Exception"));
        assertNull(QueryStatus.detailsOf(found, "java.lang.Exception"));
    }

    @Test
    void statusOfAFailure_hasItsMessage_itsTypes_andItsDetails() {
        run(() -> { throw new Invalid(List.of("text")); });

        assertTrue(QueryStatus.isFailed(found));
        assertEquals("invalid", QueryStatus.errorOf(found));
        assertTrue(QueryStatus.failedWith(found, Invalid.class.getName()));
        assertTrue(QueryStatus.failedWith(found, "java.lang.RuntimeException"));
        assertFalse(QueryStatus.failedWith(found, "java.io.IOException"));
        assertEquals("text", QueryStatus.<List<String>>detailsOf(found, Invalid.class.getName()).getFirst());
        assertNull(QueryStatus.detailsOf(found, "java.io.IOException"));
    }

    @Test
    void detailsOfAFailureWithoutDetails_areNull() {
        run(() -> { throw new IOException("no connection"); });

        assertNull(QueryStatus.detailsOf(found, "java.io.IOException"));
    }

    @Test
    void disabledQuery_isLeftOutOfARecordWithState() throws IOException {
        ctx.query("app.Search.found", found, () -> false, () -> "Milk");
        ctx.open(Boundary.id(0), "k3f9a", s -> {
            s.state("text", "a");
            s.query("found", found);
        });

        assertEquals("{\"0\":{\"s\":{\"text\":\"a\"}}}", closedBlock());
    }

    @Test
    void failure_isStateOfTheQuery_andTheRenderContinues() throws IOException {
        var exception = new IOException("no connection");
        run(() -> { throw exception; });

        var incident = incident();
        assertNull(found.data());
        assertEquals("{\"0\":{\"q\":{\"found\":{\"error\":{\"incident\":\"" + incident + "\",\"message\":\"no connection\","
                + "\"types\":[\"java.io.IOException\",\"java.lang.Exception\",\"java.lang.Throwable\"]}}}}}", block());
        assertEquals(1, logged.size());
        assertEquals(Level.SEVERE, logged.getFirst().getLevel());
        assertEquals("The query app.Search.found failed, incident " + incident, logged.getFirst().getMessage());
        assertSame(exception, logged.getFirst().getThrown());
    }

    @Test
    void failureWithDetails_isLoggedAsInfo_andGivesTheDetailsToTheBrowser() throws IOException {
        run(() -> { throw new Invalid(List.of("text")); });

        var block = block();
        assertTrue(block.endsWith(",\"details\":[\"text\"]}}}}}"), block);
        assertEquals(List.of(Level.INFO), levels());
    }

    @Test
    void detailsThatCannotBeWritten_areLeftOut_andLogged() throws IOException {
        run(() -> { throw new Invalid(new Object()); });

        var block = block();
        assertFalse(block.contains("details"), block);
        assertTrue(block.contains("\"message\":\"invalid\""), block);
        assertEquals(List.of(Level.INFO, Level.WARNING), levels());
        assertTrue(logged.getLast().getMessage().contains(incident()), logged.getLast().getMessage());
    }

    @Test
    void interruptedCall_keepsTheInterruptOfTheThread() {
        run(() -> { throw new InterruptedException(); });

        assertTrue(Thread.interrupted());
        assertNull(found.data());
    }

    @Test
    void error_isNotState_andStopsTheRender() {
        var error = new OutOfMemoryError();

        assertSame(error, assertThrows(OutOfMemoryError.class, () -> run(() -> { throw error; })));
        assertThrows(IllegalStateException.class, found::data);
        assertTrue(logged.isEmpty());
    }

    @Test
    void queryThatDidNotRun_cannotGoToTheStateBlock() {
        assertThrows(IllegalStateException.class, () -> new State().query("found", found));
    }

    @Test
    void nameOfAQuery_isInTheRecordOnce_butAStateFieldCanHaveIt() {
        run(() -> "Milk");
        var state = new State();
        state.state("found", 1);
        state.query("found", found);

        assertThrows(IllegalArgumentException.class, () -> state.query("found", found));
    }

    private void run(Callable<Object> call) {
        ctx.query("app.Search.found", found, call);
    }

    private String incident() {
        var failure = assertInstanceOf(QueryResult.Failure.class, ((ServerQuery<Object>) found).result());

        return failure.incident().toString();
    }

    private List<Level> levels() {
        return logged.stream().map(LogRecord::getLevel).toList();
    }

    private String block() throws IOException {
        ctx.open(Boundary.id(0), "k3f9a", s -> s.query("found", found));

        return closedBlock();
    }

    private String closedBlock() throws IOException {
        ctx.close();
        bytes.reset();
        ctx.stateBlock(TestCodec.JSON);
        ctx.end();
        var html = bytes.toString(StandardCharsets.UTF_8);

        return html.substring(html.indexOf('>') + 1, html.lastIndexOf('<'));
    }

    private static final class Invalid extends RuntimeException implements ErrorDetails<Object> {
        private final Object details;

        Invalid(Object details) {
            super("invalid");
            this.details = details;
        }

        @Override
        public Object details() {
            return details;
        }
    }
}
