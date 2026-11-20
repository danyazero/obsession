package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.JavaDouble;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ImportsTest {

    @Test
    void runtime_givesTheAliasOfTheManifest() {
        assertEquals("_sb", new Imports(RuntimeFixture.MANIFEST).runtime(RuntimeNames.START_BATCH));
    }

    @Test
    void importStatement_holdsTheUsedNamesOneTime_inTheOrderOfTheManifest() {
        var imports = new Imports(RuntimeFixture.MANIFEST);
        imports.runtime(RuntimeNames.QUERY);
        imports.runtime(RuntimeNames.END_BATCH);
        imports.runtime(RuntimeNames.START_BATCH);
        imports.runtime(RuntimeNames.QUERY);

        var js = new JsWriter();
        imports.print(js);

        assertEquals("""
                import {
                  startBatch as _sb,
                  endBatch as _eb,
                  query as _q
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
    void nameThatTheManifestDoesNotExport_isRejected() {
        var imports = new Imports(RuntimeFixture.MANIFEST);

        assertThrows(IllegalArgumentException.class, () -> imports.runtime("startTransition"));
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
                  formatDouble as _fd
                } from "./runtime.4f2a9c1e.js";
                """, js.finish());
    }
}
