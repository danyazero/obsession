package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.JavaDouble;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ImportsTest {

    @Test
    void importStatement_holdsTheUsedNamesOneTime_inTheOrderOfTheManifest() {
        var imports = new Imports(RuntimeFixture.MANIFEST);
        imports.runtime(RuntimeName.QUERY);
        imports.runtime(RuntimeName.END_BATCH);
        imports.runtime(RuntimeName.START_BATCH);
        imports.runtime(RuntimeName.QUERY);

        var js = new JsWriter();
        imports.print(js);

        assertEquals("""
                import {
                  endBatch,
                  query,
                  startBatch
                } from "./runtime.4f2a9c1e.js";
                """, js.finish());
    }


    @Test
    void bundleThatUsesNoRuntimeName_hasNoImport() {
        var js = new JsWriter();
        new Imports(RuntimeFixture.MANIFEST).print(js);

        assertEquals("", js.finish());
    }

    @Test
    void nameThatTheRuntimeDoesNotExport_isRejected() {
        var imports = new Imports(new RuntimeManifest("runtime.4f2a9c1e.js", List.of("signal", "effect")));

        assertThrows(IllegalArgumentException.class, () -> imports.runtime(RuntimeName.START_BATCH));
    }

    @Test
    void expressionPrinter_recordsTheNamesThatItPrints() {
        var imports = new Imports(RuntimeFixture.MANIFEST);
        var expressions = new JsExpressions(imports);
        var js = new JsWriter();

        expressions.value(new JavaDouble(new LiteralExpression(0.5, LiteralKind.DOUBLE, Position.NONE)));
        imports.print(js);

        assertEquals("""
                import {
                  formatDouble
                } from "./runtime.4f2a9c1e.js";
                """, js.finish());
    }
}
