package ua.danyazero.obsession.blueprint.type;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

class TypeRefTest {

    static List<Arguments> conversions = List.of(
            argumentSet("wider number", new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.DOUBLE), true),
            argumentSet("boxed number", new TypeRef.Primitive(PrimitiveKind.INT), TypeRef.declared("java.lang", "Integer"), true),
            argumentSet("unboxed number", TypeRef.declared("java.lang", "Integer"), new TypeRef.Primitive(PrimitiveKind.INT), true),
            argumentSet("null", new TypeRef.Null(), TypeRef.declared("java.lang", "String"), true),
            argumentSet("same number", new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.INT), false),
            argumentSet("wider reference", TypeRef.declared("java.lang", "String"), TypeRef.OBJECT, false)
    );

    @ParameterizedTest
    @FieldSource("conversions")
    void value_isConverted_whenItIsNull_orWhenOneOfTheTypesIsAnotherPrimitive(TypeRef value, TypeRef target, boolean isConverted) {
        assertEquals(isConverted, value.isConvertedTo(target));
    }
}
