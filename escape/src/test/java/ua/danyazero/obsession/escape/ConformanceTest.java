package ua.danyazero.obsession.escape;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class ConformanceTest {

    static List<Arguments> escapeTextArguments = List.of(
            argumentSet("empty", "", ""),
            argumentSet("plain text", "plain text", "plain text"),
            argumentSet("replaces ampersand", "a & b", "a &amp; b"),
            argumentSet("replaces angle bracket", "<b>bold</b>", "&lt;b>bold&lt;/b>"),
            argumentSet("escapes an entity again", "&amp;", "&amp;amp;"),
            argumentSet("keeps quotes and greater-than", "\"quotes\" and 'apostrophes' > stay", "\"quotes\" and 'apostrophes' > stay"),
            argumentSet("keeps non-ASCII", "їжак 😀", "їжак 😀")
    );

    @ParameterizedTest
    @FieldSource("escapeTextArguments")
    void textEscape(String input, String expected) throws IOException {
        var out = new StringBuilder();
        Escape.text(input, out);

        assertEquals(expected, out.toString());
    }

    static List<Arguments> escapeKeyArguments = List.of(
            argumentSet("empty", "", ""),
            argumentSet("safe characters", "Task_42.v2:a", "Task_42.v2:a"),
            argumentSet("space", "a b", "a~0020b"),
            argumentSet("equals sign", "k=v", "k~003dv"),
            argumentSet("dash", "a-1", "a~002d1"),
            argumentSet("tilde", "~0041", "~007e0041"),
            argumentSet("close of a comment", "-->", "~002d~002d~003e"),
            argumentSet("non-ASCII letter", "ї", "~0457"),
            argumentSet("surrogate pair", "😀", "~d83d~de00")
    );

    @ParameterizedTest
    @FieldSource("escapeKeyArguments")
    void keyEscape(String input, String expected) throws IOException {
        var out = new StringBuilder();
        Escape.key(input, out);

        assertEquals(expected, out.toString());
    }

    static List<Arguments> keysArguments = List.of(
            argumentSet("different keys", List.of("Milk", "Bread"), List.of("Milk", "Bread")),
            argumentSet("one key three times", List.of("Milk", "Milk", "Milk"), List.of("Milk", "Milk-1", "Milk-2")),
            argumentSet("each key has its own count", List.of("a", "b", "a", "b"), List.of("a", "b", "a-1", "b-1")),
            argumentSet("repeat does not collide with a dash", List.of("a", "a-1", "a"), List.of("a", "a~002d1", "a-1")),
            argumentSet("number keys", List.of(1, 2, 1), List.of("1", "2", "1-1")),
            argumentSet("number and its text are one key", List.of(1, "1"), List.of("1", "1-1")),
            argumentSet("escaped key repeats", List.of("a b", "a b"), List.of("a~0020b", "a~0020b-1"))
    );

    @ParameterizedTest
    @FieldSource("keysArguments")
    void keysOfOneList(List<Object> input, List<String> expected) {
        var keys = new Keys();

        assertEquals(expected, input.stream().map(keys::next).toList());
    }
}
