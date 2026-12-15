package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.api.list.ReactiveList;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class TypesTest {

    private ReactiveList<String> titles;
    private Map<String, List<Integer>> groups;
    private Map.Entry<String, Integer> entry;

    @Test
    void type_isEqualToTheTypeThatJavaGives() throws NoSuchFieldException {
        assertSameType(field("titles"), Types.of(ReactiveList.class, String.class));
        assertSameType(field("groups"), Types.of(Map.class, String.class, Types.of(List.class, Integer.class)));
    }

    @Test
    void nestedType_hasItsOwner() throws NoSuchFieldException {
        var type = Types.of(Map.Entry.class, String.class, Integer.class);

        assertEquals(Map.class, type.getOwnerType());
        assertSameType(field("entry"), type);
    }

    @Test
    void wrongNumberOfArguments_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> Types.of(List.class));
        assertThrows(IllegalArgumentException.class, () -> Types.of(List.class, String.class, String.class));
    }

    @Test
    void argumentsCannotBeChangedFromOutside() {
        var arguments = new Type[] { String.class };
        var type = Types.of(List.class, arguments);
        arguments[0] = Integer.class;
        type.getActualTypeArguments()[0] = Integer.class;

        assertEquals(Types.of(List.class, String.class), type);
    }

    private static Type field(String name) throws NoSuchFieldException {
        return TypesTest.class.getDeclaredField(name).getGenericType();
    }

    private static void assertSameType(Type expected, Type actual) {
        assertEquals(expected, actual);
        assertEquals(actual, expected);
        assertEquals(expected.hashCode(), actual.hashCode());
        assertEquals(expected.getTypeName(), actual.getTypeName());
    }
}
