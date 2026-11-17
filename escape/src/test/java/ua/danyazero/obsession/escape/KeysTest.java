package ua.danyazero.obsession.escape;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class KeysTest {

    @Test
    void key_isEscaped() {
        assertEquals("a~0020b", new Keys().next("a b"));
    }

    @Test
    void numberKey_isWrittenAsJavaWritesIt() {
        assertEquals("42", new Keys().next(42));
        assertEquals("7", new Keys().next(7L));
    }

    @Test
    void repeatedKey_getsTheNumberOfTheRepeat() {
        var keys = new Keys();

        assertEquals(List.of("Milk", "Bread", "Milk-1", "Milk-2", "Bread-1"),
                Stream.of("Milk", "Bread", "Milk", "Milk", "Bread").map(keys::next).toList());
    }

    @Test
    void repeat_doesNotCollideWithAKeyThatHasADash() {
        var keys = new Keys();

        assertEquals(List.of("a", "a~002d1", "a-1"), Stream.of("a", "a-1", "a").map(keys::next).toList());
    }

    @Test
    void equalTextOfDifferentTypes_isTheSameKey() {
        var keys = new Keys();

        assertEquals("1", keys.next(1));
        assertEquals("1-1", keys.next("1"));
    }

    @Test
    void eachListHasItsOwnCount() {
        var first = new Keys();
        var second = new Keys();
        first.next("a");

        assertEquals("a", second.next("a"));
    }
}
