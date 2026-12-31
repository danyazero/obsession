package ua.danyazero.obsession.generator.names;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.plan.Address;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class JsNamesTest {

    @Test
    void eachKindOfName_hasItsOwnMark() {
        assertEquals("$count", JsNames.state("count"));
        assertEquals("task$", JsNames.local("task"));
        assertEquals("widget$chart", JsNames.widget("chart"));
        assertEquals("e3", JsNames.element(new Address(3)));
    }

    @Test
    void reservedWordOfJavaScript_isSafeAfterTheMark() {
        assertEquals("$function", JsNames.state("function"));
        assertEquals("let$", JsNames.local("let"));
    }

    @Test
    void javaNameWithADollar_isRejected_becauseTheMarksCanCollide() {
        assertThrows(IllegalArgumentException.class, () -> JsNames.state("a$"));
        assertThrows(IllegalArgumentException.class, () -> JsNames.local("$a"));
    }

    @Test
    void syntheticName_keepsItsName_becauseItCannotBeTheNameOfADeveloper() {
        assertEquals("s$0", JsNames.local("s$0"));
        assertThrows(IllegalArgumentException.class, () -> JsNames.local("s-$0"));
        assertThrows(IllegalArgumentException.class, () -> JsNames.local("s$"));
    }

    @Test
    void textThatIsNotAJavaName_isRejected() {
        for (var name : new String[] {"", "1a", "a-b", "a b"}) {
            assertThrows(IllegalArgumentException.class, () -> JsNames.local(name), name);
        }
    }
}
