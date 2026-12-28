package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

import javax.lang.model.util.ElementFilter;
import java.lang.reflect.Modifier;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class MarkerTest {

    static final List<Marker<?>> MARKERS = List.of(Marker.LIST_STEP, Marker.LIST_READ, Marker.LIST_CHANGE,
            Marker.EDIT_STEP, Marker.REF_READ, Marker.REF_ACTION, Marker.QUERY_STEP, Marker.QUERY_USE);

    private static final List<String> MARKED = List.of("list.ReactiveList", "list.Ref", "list.Edit", "query.Query");

    @ParameterizedTest
    @FieldSource("MARKERS")
    void eachKindIsOnAMethodOfTheApi(Marker<?> marker) throws Exception {
        assertEquals(kindsOf(marker), kindsInApi(marker));
    }

    @ParameterizedTest
    @FieldSource("MARKERS")
    void annotation_isNotVisibleToAnApplication(Marker<?> marker) throws Exception {
        assertFalse(Modifier.isPublic(Class.forName(marker.annotation()).getModifiers()));
    }

    @Test
    void methodWithoutTheAnnotation_andWithAnotherOne_hasNoKind() throws Exception {
        var fx = JavacFixture.compile("class T { @Deprecated(since = \"1\") void old() { } void plain() { } }");

        for (var method : ElementFilter.methodsIn(fx.elements.getTypeElement("T").getEnclosedElements())) {
            assertTrue(Marker.LIST_STEP.of(method).isEmpty());
        }
    }

    private static <K extends Enum<K>> Set<K> kindsOf(Marker<K> marker) {
        return EnumSet.allOf(marker.kinds());
    }

    private static Set<Object> kindsInApi(Marker<?> marker) throws Exception {
        var fx = JavacFixture.compile("class T { }");
        var kinds = new HashSet<>();
        for (var name : MARKED) {
            var type = fx.elements.getTypeElement("ua.danyazero.obsession.api." + name);
            for (var method : ElementFilter.methodsIn(type.getEnclosedElements())) {
                marker.of(method).ifPresent(kinds::add);
            }
        }

        return kinds;
    }
}
