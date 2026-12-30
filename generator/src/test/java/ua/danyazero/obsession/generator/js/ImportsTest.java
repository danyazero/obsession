package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.JsExport;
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
        var imports = new Imports(RuntimeFixture.MANIFEST, List.of());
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
    void eachModule_hasOneImportWithItsFunctions_andTheOrderOfUseDoesNotChangeTheAliases() {
        var other = new JsExport("acme-charts/charts.js", "valid");
        var firstError = new JsExport("acme-forms/validators.js", "firstError");
        var valid = new JsExport("acme-forms/validators.js", "valid");
        var imports = new Imports(RuntimeFixture.MANIFEST, List.of(other, firstError, valid));

        assertEquals("_x2", imports.function(valid));
        assertEquals("_x0", imports.function(other));
        assertEquals("_x1", imports.function(firstError));
        imports.runtime(RuntimeName.START);

        var js = new JsWriter();
        imports.print(js);

        assertEquals("""
                import {
                  start
                } from "./runtime.4f2a9c1e.js";
                import { valid as _x0 } from "./js/acme-charts/charts.js";
                import { firstError as _x1, valid as _x2 } from "./js/acme-forms/validators.js";
                """, js.finish());
    }

    @Test
    void functionThatNoComponentOfThePageHas_isRejected() {
        var imports = new Imports(RuntimeFixture.MANIFEST, List.of(new JsExport("acme/forms.js", "valid")));

        assertThrows(IllegalArgumentException.class, () -> imports.function(new JsExport("acme/charts.js", "valid")));
    }

    @Test
    void bundleThatUsesNoRuntimeName_hasNoImport() {
        var js = new JsWriter();
        new Imports(RuntimeFixture.MANIFEST, List.of()).print(js);

        assertEquals("", js.finish());
    }

    @Test
    void nameThatTheRuntimeDoesNotExport_isRejected() {
        var imports = new Imports(new RuntimeManifest("runtime.4f2a9c1e.js", List.of("signal", "effect")), List.of());

        assertThrows(IllegalArgumentException.class, () -> imports.runtime(RuntimeName.START_BATCH));
    }

    @Test
    void expressionPrinter_recordsTheNamesThatItPrints() {
        var imports = new Imports(RuntimeFixture.MANIFEST, List.of());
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
