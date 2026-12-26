package ua.danyazero.obsession.escape;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class KeyTextTest {

    @Test
    void stringAndCharacter_areTheirText() {
        assertEquals("Milk", KeyText.of("Milk"));
        assertEquals("a", KeyText.of('a'));
        assertEquals("true", KeyText.of(true));
    }

    @Test
    void wholeNumber_hasNoFraction() {
        assertEquals("1", KeyText.of(1.0));
        assertEquals("42", KeyText.of(42));
        assertEquals("0", KeyText.of(-0.0));
    }

    @Test
    void float_isTheNumberThatTheBrowserReads() {
        assertEquals("0.10000000149011612", KeyText.of(0.1f));
        assertEquals("2.5", KeyText.of(2.5f));
    }

    @Test
    void number_usesAnExponentWhereJavaScriptUsesIt() {
        assertEquals("10000000", KeyText.of(1.0E7));
        assertEquals("100000000000000000000", KeyText.of(1.0E20));
        assertEquals("1.5e+21", KeyText.of(1.5E21));
        assertEquals("0.0000012345", KeyText.of(1.2345E-6));
        assertEquals("1e-7", KeyText.of(1.0E-7));
    }

    @Test
    void longBeyondTheSafeIntegers_isTheNumberThatTheBrowserReads() {
        assertEquals("9007199254740992", KeyText.of(9007199254740993L));
    }

    @Test
    void integerTypes_areTheirDecimalDigits() {
        assertEquals("-7", KeyText.of(-7));
        assertEquals("2147483647", KeyText.of(Integer.MAX_VALUE));
        assertEquals("-32768", KeyText.of(Short.MIN_VALUE));
        assertEquals("-128", KeyText.of(Byte.MIN_VALUE));
    }

    @Test
    void longUpToTheSafeIntegers_isItsDecimalDigits() {
        assertEquals("9007199254740992", KeyText.of(9007199254740992L));
        assertEquals("-9007199254740992", KeyText.of(-9007199254740992L));
        assertEquals("-9223372036854776000", KeyText.of(Long.MIN_VALUE));
    }

    @Test
    void wholeNumber_isTheSameTextOnBothWays() {
        for (int value = -100_000; value <= 100_000; value++) {
            assertEquals(KeyText.number(value), KeyText.of(value));
            assertEquals(KeyText.number(value), KeyText.of((long) value));
        }
    }

    @Test
    void numberThatIsNotFinite_isItsName() {
        assertEquals("NaN", KeyText.of(Double.NaN));
        assertEquals("-Infinity", KeyText.of(Double.NEGATIVE_INFINITY));
    }
}
