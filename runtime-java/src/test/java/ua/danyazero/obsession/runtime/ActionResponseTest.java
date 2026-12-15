package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.api.action.ErrorDetails;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

public class ActionResponseTest {

    private static final UUID INCIDENT = UUID.fromString("5f0c2e9a-3b1d-4c7e-9a2f-1d8e6b4c0a37");
    private static final String TYPES = "\"types\":[\"java.lang.IllegalStateException\",\"java.lang.RuntimeException\",\"java.lang.Exception\",\"java.lang.Throwable\"]";

    private final Logger logger = Logger.getLogger(ActionResponse.class.getName());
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
    void doneRuns_giveOneResultEach_inTheOrderOfTheRuns() throws IOException {
        var response = new ActionResponse(List.of(
                RunResult.NONE,
                new RunResult.Value("Write"),
                new RunResult.Written("count", 3),
                new RunResult.Value(null),
                new RunResult.Written("task", null)
        ), null);

        assertEquals(
                "{\"results\":[{},{\"value\":\"Write\"},{\"set\":{\"count\":3}},{\"value\":null},{\"set\":{\"task\":null}}]}",
                json(response)
        );
    }

    @Test
    void failedRun_isTheRunAfterTheLastResult() throws IOException {
        var response = new ActionResponse(List.of(new RunResult.Written("count", 3)), failure(new IllegalStateException("no tasks")));

        assertEquals(
                "{\"results\":[{\"set\":{\"count\":3}}],\"error\":{\"at\":1,\"incident\":\"" + INCIDENT + "\",\"message\":\"no tasks\"," + TYPES + "}}",
                json(response)
        );
    }

    @Test
    void failureOfTheFirstRun_withoutMessage() throws IOException {
        var response = new ActionResponse(List.of(), failure(new IllegalStateException()));

        assertEquals("{\"results\":[],\"error\":{\"at\":0,\"incident\":\"" + INCIDENT + "\",\"message\":null," + TYPES + "}}", json(response));
    }

    @Test
    void errorDetails_areWrittenAsState() throws IOException {
        var response = new ActionResponse(List.of(), failure(new NotFound(Map.of("id", 7))));

        assertEquals(
                "{\"results\":[],\"error\":{\"at\":0,\"incident\":\"" + INCIDENT + "\",\"message\":\"not found\",\"types\":[\""
                        + NotFound.class.getName() + "\",\"java.lang.RuntimeException\",\"java.lang.Exception\",\"java.lang.Throwable\"],"
                        + "\"details\":{\"id\":7}}}",
                json(response)
        );
        assertTrue(logged.isEmpty());
    }

    @Test
    void detailsThatCannotBeWritten_areLeftOut_andLogged() throws IOException {
        var response = new ActionResponse(List.of(), failure(new NotFound(new Object())));

        var json = json(response);

        assertFalse(json.contains("details"), json);
        assertTrue(json.contains("\"message\":\"not found\""), json);
        assertEquals(List.of(Level.WARNING), logged.stream().map(LogRecord::getLevel).toList());
    }

    @Test
    void detailsThatThrow_areLeftOut_andLogged() throws IOException {
        var response = new ActionResponse(List.of(), failure(new BrokenDetails()));

        var json = json(response);

        assertFalse(json.contains("details"), json);
        assertInstanceOf(IllegalStateException.class, logged.getFirst().getThrown());
    }

    @Test
    void resultThatCannotBeWritten_failsTheResponse() {
        var response = new ActionResponse(List.of(new RunResult.Value(new Object())), failure(new NotFound(Map.of("id", 7))));

        var thrown = assertThrows(IllegalArgumentException.class, () -> json(response));

        assertEquals(1, thrown.getSuppressed().length);
        assertTrue(logged.isEmpty());
    }

    @Test
    void failure_hasAnIncidentIdAndAnException() {
        assertThrows(NullPointerException.class, () -> new ActionResponse.Failure(null, new IllegalStateException()));
        assertThrows(NullPointerException.class, () -> new ActionResponse.Failure(INCIDENT, null));
    }

    @Test
    void writtenValue_hasAKey() {
        assertThrows(NullPointerException.class, () -> new RunResult.Written(null, 3));
    }

    private static ActionResponse.Failure failure(Throwable exception) {
        return new ActionResponse.Failure(INCIDENT, exception);
    }

    private static String json(ActionResponse response) throws IOException {
        return new String(response.json(TestCodec.JSON), StandardCharsets.UTF_8);
    }

    private static final class NotFound extends RuntimeException implements ErrorDetails<Object> {
        private final Object details;

        NotFound(Object details) {
            super("not found");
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
            throw new IllegalStateException("no details");
        }
    }
}
