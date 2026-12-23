package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.api.list.ReactiveList;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class JacksonStateCodecTest {

    private final JacksonStateCodec codec = new JacksonStateCodec();

    @Test
    void instant_isUtcWithNineDigitsOfTheFraction_soItsTextSortsAsTheTime() {
        assertEquals("[\"2026-12-03T10:15:30.000000000Z\",\"2026-12-03T10:15:30.500000000Z\",\"2026-12-03T10:15:30.000000001Z\"]",
                encode(List.of(
                        Instant.parse("2026-12-03T10:15:30Z"),
                        Instant.parse("2026-12-03T10:15:30.5Z"),
                        Instant.ofEpochSecond(Instant.parse("2026-12-03T10:15:30Z").getEpochSecond(), 1))));
    }

    @Test
    void instant_keepsTheNanoseconds_whenItIsReadBack() {
        var instant = Instant.ofEpochSecond(1_764_756_930L, 123_456_789);

        assertEquals(instant, Instant.parse(encode(instant).replace("\"", "")));
    }

    @Test
    void localDateAndTime_areIsoText() {
        assertEquals("[\"2026-12-03\",\"2026-12-03T10:15:30.25\"]",
                encode(List.of(LocalDate.of(2026, 12, 3), LocalDateTime.of(2026, 12, 3, 10, 15, 30, 250_000_000))));
    }

    @Test
    void text_isUtf8_andALoneSurrogateKeepsItsCode() {
        assertEquals("[\"Ünï 😀\",\"a\\uD800\"]", encode(List.of("Ünï 😀", "a\uD800")));
    }

    record Tag(String name) { }

    record Task(String title, ReactiveList<Tag> tags) { }

    @Test
    void reactiveList_isAnArrayOfItsItems_alsoInARecord() {
        assertEquals("[{\"title\":\"Write\",\"tags\":[{\"name\":\"home\"}]},{\"title\":\"Read\",\"tags\":[]}]",
                encode(ReactiveList.of(new Task("Write", ReactiveList.of(new Tag("home"))), new Task("Read", ReactiveList.of()))));
    }

    private String encode(Object value) {
        var bytes = new ByteArrayOutputStream();
        codec.write(value, bytes);

        return bytes.toString(StandardCharsets.UTF_8);
    }
}
