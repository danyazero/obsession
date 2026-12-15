package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class RunArgumentsTest {

    private static final Arguments REQUEST = new Arguments() {
        @Override
        @SuppressWarnings("unchecked")
        public <T> T get(String key, Type type) {
            if (!key.equals("count")) throw new InvalidRequestException("The request has no argument " + key);

            return (T) (Object) 1;
        }
    };

    @Test
    void writtenValue_isTakenBeforeTheValueOfTheRequest() {
        var args = new RunArguments(REQUEST, Map.of("count", 5));

        assertEquals(5, (int) args.get("count", int.class));
    }

    @Test
    void writtenNull_isAValue() {
        var written = new HashMap<String, Object>();
        written.put("title", null);
        var args = new RunArguments(REQUEST, written);

        assertNull(args.get("title", String.class));
        assertNull(args.failure());
    }

    @Test
    void failureOfTheRequest_isKept() {
        var args = new RunArguments(REQUEST, Map.of());

        assertEquals(1, (int) args.get("count", int.class));
        assertNull(args.failure());

        var failure = assertThrows(InvalidRequestException.class, () -> args.get("title", String.class));
        assertSame(failure, args.failure());
    }
}
