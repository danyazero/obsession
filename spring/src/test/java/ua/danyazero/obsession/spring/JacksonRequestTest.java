package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.api.list.ReactiveList;
import ua.danyazero.obsession.runtime.ActionRequest;
import ua.danyazero.obsession.runtime.InvalidRequestException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class JacksonRequestTest {

    private final JacksonStateCodec codec = new JacksonStateCodec();

    private ReactiveList<Task> listOfTasks;

    record Tag(String name) { }

    record Task(String title, boolean done, ReactiveList<Tag> tags) { }

    enum Priority { LOW, HIGH }

    @Test
    void runs_keepTheirOrder_andArgumentsAreReadByName() throws IOException {
        var request = read("""
                {"runs":[{"action":"add","args":{"title":"Write","count":3,"priority":"HIGH"}},{"action":"add.2","args":{}}]}""");

        assertEquals(List.of("add", "add.2"), request.runs().stream().map(ActionRequest.Run::action).toList());
        var args = request.runs().getFirst().args();
        assertEquals(3, assertInstanceOf(Integer.class, args.get("count", int.class)));
        assertEquals("Write", args.get("title", String.class));
        assertEquals(Priority.HIGH, args.get("priority", Priority.class));
    }

    @Test
    void reactiveList_isReadWithTheTypeOfItsItems_alsoInARecord() throws Exception {
        var args = read("""
                {"runs":[{"action":"add","args":{"tasks":[{"title":"Write","done":false,"tags":[{"name":"home"}]}]}}]}""")
                .runs().getFirst().args();

        ReactiveList<Task> tasks = args.get("tasks", tasksType());

        assertEquals(List.of(new Task("Write", false, ReactiveList.of(new Tag("home")))), tasks.toList());
        assertInstanceOf(ReactiveList.class, tasks.toList().getFirst().tags());
    }

    @Test
    void nullList_isReadAsNull() throws Exception {
        var args = read("{\"runs\":[{\"action\":\"add\",\"args\":{\"tasks\":null}}]}").runs().getFirst().args();

        assertNull(args.get("tasks", tasksType()));
    }

    @Test
    void instant_isReadBackWithTheNanoseconds() throws IOException {
        var args = read("{\"runs\":[{\"action\":\"add\",\"args\":{\"at\":\"2026-12-03T10:15:30.000000001Z\"}}]}")
                .runs().getFirst().args();

        assertEquals(Instant.ofEpochSecond(Instant.parse("2026-12-03T10:15:30Z").getEpochSecond(), 1), args.get("at", Instant.class));
    }

    record Sample(double value, Double boxed, float small, String text) { }

    private ReactiveList<Double> listOfDoubles;

    @ParameterizedTest
    @ValueSource(doubles = { Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY })
    void nonFiniteNumber_isReadFromItsText_alsoInARecordAndAList(double value) throws Exception {
        var args = read("""
                {"runs":[{"action":"add","args":{"value":"#","list":["#",1.5],"sample":{"value":"#","boxed":"#","small":"#","text":"#"}}}]}"""
                .replace("#", String.valueOf(value))).runs().getFirst().args();

        assertEquals(value, args.<Double>get("value", double.class));
        assertEquals(value, args.<Double>get("value", Double.class));
        assertEquals(String.valueOf(value), args.get("value", String.class));
        assertEquals(new Sample(value, value, (float) value, String.valueOf(value)), args.get("sample", Sample.class));
        ReactiveList<Double> list = args.get("list", JacksonRequestTest.class.getDeclaredField("listOfDoubles").getGenericType());
        assertEquals(List.of(value, 1.5), list.toList());
    }

    @Test
    void missingArgument_orValueOfAnotherType_isInvalid() throws IOException {
        var args = read("{\"runs\":[{\"action\":\"add\",\"args\":{\"count\":\"many\",\"done\":null}}]}")
                .runs().getFirst().args();

        assertThrows(InvalidRequestException.class, () -> args.get("title", String.class));
        assertThrows(InvalidRequestException.class, () -> args.get("count", int.class));
        assertThrows(InvalidRequestException.class, () -> args.get("done", boolean.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "not json",
            "[]",
            "{}",
            "{\"runs\":{}}",
            "{\"runs\":[]}",
            "{\"runs\":[{\"args\":{}}]}",
            "{\"runs\":[{\"action\":3,\"args\":{}}]}",
            "{\"runs\":[{\"action\":\"add\"}]}",
            "{\"runs\":[{\"action\":\"add\",\"args\":[]}]}",
            "{\"runs\":[{\"action\":\"add\",\"args\":{}}]} {}"
    })
    void malformedRequest_isInvalid(String body) {
        assertThrows(InvalidRequestException.class, () -> read(body));
    }

    @Test
    void failureOfTheStream_isNotAnInvalidRequest() {
        var broken = new IOException("Connection reset");
        var in = new InputStream() {
            @Override
            public int read() throws IOException {
                throw broken;
            }

            @Override
            public int read(byte[] bytes, int offset, int length) throws IOException {
                throw broken;
            }
        };

        assertSame(broken, assertThrows(IOException.class, () -> codec.read(in)));
    }

    private static Type tasksType() throws NoSuchFieldException {
        return JacksonRequestTest.class.getDeclaredField("listOfTasks").getGenericType();
    }

    private ActionRequest read(String body) throws IOException {
        return codec.read(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
    }
}
