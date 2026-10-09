package ua.danyazero.obsession.analyzer;

import com.sun.source.util.TreePath;
import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;

import javax.lang.model.util.ElementFilter;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JavacPrintedNameTest {

    @Test
    void primitive_isItsKeyword() throws Exception {
        assertEquals("int", printedTypeOf("int field;"));
        assertEquals("boolean", printedTypeOf("boolean field;"));
    }

    @Test
    void plainClass_isQualified() throws Exception {
        assertEquals("java.lang.String", printedTypeOf("String field;"));
    }

    @Test
    void nestedClass_usesItsQualifiedName() throws Exception {
        assertEquals("java.util.Map.Entry", printedTypeOf("java.util.Map.Entry field;"));
    }

    @Test
    void typeArguments_arePrintedWithACommaAndSpace() throws Exception {
        assertEquals("java.util.List<java.lang.String>", printedTypeOf("java.util.List<String> field;"));
        assertEquals("java.util.Map<java.lang.String, java.lang.Integer>",
                printedTypeOf("java.util.Map<String, Integer> field;"));
    }

    @Test
    void nestedTypeArguments_arePrintedRecursively() throws Exception {
        assertEquals("java.util.Map<java.lang.String, java.util.List<java.lang.Integer>>",
                printedTypeOf("java.util.Map<String, java.util.List<Integer>> field;"));
    }

    @Test
    void arrays_appendBrackets() throws Exception {
        assertEquals("java.lang.String[]", printedTypeOf("String[] field;"));
        assertEquals("int[][]", printedTypeOf("int[][] field;"));
        assertEquals("java.util.List<java.lang.String>[]", printedTypeOf("java.util.List<String>[] field;"));
    }

    @Test
    void wildcards_keepTheirBounds() throws Exception {
        assertEquals("java.util.List<?>", printedTypeOf("java.util.List<?> field;"));
        assertEquals("java.util.List<? extends java.lang.Number>",
                printedTypeOf("java.util.List<? extends Number> field;"));
        assertEquals("java.util.List<? super java.lang.Integer>",
                printedTypeOf("java.util.List<? super Integer> field;"));
    }

    @Test
    void typeVariable_isPrintedAsItsErasure() throws Exception {
        assertEquals("java.lang.Object", printedTypeOf("T", "E field;", "<E>"));
        assertEquals("java.lang.Number", printedTypeOf("T", "N field;", "<N extends Number>"));
    }

    @Test
    void typeVariableArgument_isErasedInsideTheGeneric() throws Exception {
        assertEquals("java.util.List<java.lang.Object>", printedTypeOf("T", "java.util.List<E> field;", "<E>"));
    }

    private static String printedTypeOf(String declaration) throws Exception {
        return printedTypeOf("T", declaration, "");
    }

    private static String printedTypeOf(String name, String declaration, String typeParameters) throws Exception {
        var fx = JavacFixture.compile("class " + name + typeParameters + " {\n" + declaration + "\n}\n");
        var type = fx.unit.getTypeDecls().getFirst();
        var owner = fx.javac.typeOf(TreePath.getPath(fx.unit, type)).orElseThrow();
        var field = ElementFilter.fieldsIn(owner.getEnclosedElements()).getFirst();

        return fx.javac.printedName(field.asType());
    }
}
