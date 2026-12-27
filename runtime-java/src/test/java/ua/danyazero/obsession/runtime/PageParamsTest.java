package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PageParamsTest {

    private static final PageRequest REQUEST = new PageRequest() {

        private final Map<String, List<String>> query = Map.of(
                "page", List.of("2"),
                "tag", List.of("a", "b"),
                "empty", List.of(""));

        @Override
        public String path(String name) {
            return name.equals("id") ? "42" : null;
        }

        @Override
        public List<String> query(String name) {
            return query.getOrDefault(name, List.of());
        }
    };

    @Test
    void pathParam_isParsedWithItsType() {
        long id = PageParams.path(REQUEST, "id", PageParams::asLong);

        assertEquals(42, id);
    }

    @Test
    void pathParamThatTheRouteDoesNotHave_isAnErrorOfTheShell() {
        var failure = assertThrows(IllegalStateException.class, () -> PageParams.path(REQUEST, "slug", PageParams::asString));

        assertEquals("The route of the page has no path parameter 'slug'", failure.getMessage());
    }

    @Test
    void queryParam_isParsedWithItsType_andAnOptionalOneIsNullWhenTheQueryDoesNotHaveIt() {
        int page = PageParams.query(REQUEST, "page", PageParams::asInt);

        assertEquals(2, page);
        assertEquals(2, PageParams.optionalQuery(REQUEST, "page", PageParams::asInt));
        assertEquals("", PageParams.optionalQuery(REQUEST, "empty", PageParams::asString));
        assertNull(PageParams.optionalQuery(REQUEST, "sort", PageParams::asString));
    }

    @Test
    void missingQueryParam_thatThePageNeeds_isNotValid() {
        var failure = assertThrows(PageParamException.class, () -> PageParams.query(REQUEST, "sort", PageParams::asString));

        assertEquals("The page needs the query parameter 'sort'", failure.getMessage());
    }

    @Test
    void queryParamWithManyValues_isNotValid_alsoWhenItIsOptional() {
        var failure = assertThrows(PageParamException.class, () -> PageParams.optionalQuery(REQUEST, "tag", PageParams::asString));

        assertEquals("The query parameter 'tag' has 2 values, but the page takes one", failure.getMessage());
    }

    @Test
    void valueThatItsTypeDoesNotAccept_isNotValid() {
        var failure = assertThrows(PageParamException.class, () -> PageParams.query(REQUEST, "empty", PageParams::asInt));

        assertEquals("The value of the page parameter 'empty' is not valid", failure.getMessage());
        assertInstanceOf(NumberFormatException.class, failure.getCause());
    }

    @Test
    void values_inTheirOneForm_areAccepted() {
        assertEquals(-7, PageParams.asInt("-7"));
        assertEquals(Long.MAX_VALUE, PageParams.asLong("9223372036854775807"));
        assertTrue(PageParams.asBoolean("true"));
        assertFalse(PageParams.asBoolean("false"));
        assertEquals(DayOfWeek.MONDAY, PageParams.asEnum(DayOfWeek.class).apply("MONDAY"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "+5", "05", "-0", "5.0", " 5", "2147483648" })
    void int_inAnotherForm_orOutOfItsRange_isNotAccepted(String value) {
        assertThrows(IllegalArgumentException.class, () -> PageParams.asInt(value));
    }

    @ParameterizedTest
    @ValueSource(strings = { "+5", "007", "9223372036854775808" })
    void long_inAnotherForm_orOutOfItsRange_isNotAccepted(String value) {
        assertThrows(IllegalArgumentException.class, () -> PageParams.asLong(value));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "TRUE", "1", "yes" })
    void boolean_otherThanTrueOrFalse_isNotAccepted(String value) {
        assertThrows(IllegalArgumentException.class, () -> PageParams.asBoolean(value));
    }

    @ParameterizedTest
    @ValueSource(strings = { "monday", "Monday", "" })
    void enum_otherThanTheNameOfAConstant_isNotAccepted(String value) {
        var type = PageParams.asEnum(DayOfWeek.class);

        assertThrows(IllegalArgumentException.class, () -> type.apply(value));
    }
}
