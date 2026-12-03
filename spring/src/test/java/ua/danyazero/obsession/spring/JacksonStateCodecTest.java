package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;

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
                codec.encode(List.of(
                        Instant.parse("2026-12-03T10:15:30Z"),
                        Instant.parse("2026-12-03T10:15:30.5Z"),
                        Instant.ofEpochSecond(Instant.parse("2026-12-03T10:15:30Z").getEpochSecond(), 1))));
    }

    @Test
    void instant_keepsTheNanoseconds_whenItIsReadBack() {
        var instant = Instant.ofEpochSecond(1_764_756_930L, 123_456_789);

        assertEquals(instant, Instant.parse(codec.encode(instant).replace("\"", "")));
    }

    @Test
    void localDateAndTime_areIsoText() {
        assertEquals("[\"2026-12-03\",\"2026-12-03T10:15:30.25\"]",
                codec.encode(List.of(LocalDate.of(2026, 12, 3), LocalDateTime.of(2026, 12, 3, 10, 15, 30, 250_000_000))));
    }
}
