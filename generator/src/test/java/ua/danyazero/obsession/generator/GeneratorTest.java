package ua.danyazero.obsession.generator;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.IsomorphicCall;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.SharedConstant;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.generator.js.RuntimeManifest;
import ua.danyazero.obsession.generator.js.RuntimeName;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.plan.Address;
import ua.danyazero.obsession.plan.BoundElement;
import ua.danyazero.obsession.plan.UnitKind;
import ua.danyazero.obsession.plan.UnitPlan;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class GeneratorTest {

    private static final Position AT = Position.NONE;

    private static final RuntimeManifest RUNTIME = new RuntimeManifest(
            "runtime.4f2a9c1e.js",
            Arrays.stream(RuntimeName.values()).map(RuntimeName::export).toList()
    );

    private static final JsExport VALID = new JsExport("acme/forms.js", "valid");

    private static final Component HOME = new Component(
            "k3f9a",
            new ComponentBlueprint("app.Home", "Home", "Home.java", true, new PageConfig("/", "Home", "en", List.of()), null,
                    List.of(new StateField("count", new TypeRef.Primitive(PrimitiveKind.INT), null)), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null),
            new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(
                    new BoundElement("button", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(),
                            new BinaryExpression(new LiteralExpression("n=", LiteralKind.STRING, AT), BinaryOperator.ADD,
                                    new VariableExpression("count", VariableKind.STATE, AT), AT)))));

    @Test
    void component_givesTheRendererInThePackageOfTheComponent() {
        var output = Generator.component(new Component(HOME.hash(), HOME.blueprint(), HOME.plan()), FieldAccess.DIRECT);

        assertEquals(new ClassName("app", "Home$$Renderer"), output.name());
        assertTrue(output.source().startsWith("package app;\n"), output.source());
        assertTrue(output.source().contains("public final class Home$$Renderer {"), output.source());
    }

    @Test
    void page_namesTheBundleWithThePageHashAndTheContentHash() {
        var output = Generator.page(new Page(null, HOME, RUNTIME, List.of(HOME), List.of(HOME.blueprint())));

        var content = Hash.hex(output.bundle().content().getBytes(StandardCharsets.UTF_8)).substring(0, 8);
        assertEquals("k3f9a." + content + ".js", output.bundle().file());
        assertTrue(output.bundle().content().contains("} from \"./runtime.4f2a9c1e.js\";"), output.bundle().content());
    }

    @Test
    void page_givesTheShellWithTheNamesOfTheBundleAndTheRuntime() {
        var output = Generator.page(new Page(null, HOME, RUNTIME, List.of(HOME), List.of(HOME.blueprint())));

        assertEquals(new ClassName("app", "Home$$Page"), output.shell());
        assertTrue(output.source().contains("urls.assets() + \"" + output.bundle().file() + "\""), output.source());
        assertTrue(output.source().contains("urls.assets() + \"runtime.4f2a9c1e.js\""), output.source());
    }

    @Test
    void page_withoutRules_hasNoStylesheet() {
        var output = Generator.page(new Page(null, HOME, RUNTIME, List.of(HOME), List.of(HOME.blueprint())));

        assertFalse(output.hasStylesheet());
        assertFalse(output.source().contains("stylesheet"), output.source());
    }

    @Test
    void page_namesTheStylesheetWithThePageHashAndTheContentHash_andLinksIt() {
        var rule = new CssRule("oa", RuleScope.PLAIN, "color", "red", 0);
        var badge = new ComponentBlueprint("app.Badge", "Badge", "Badge.java", false, null, null,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(rule), List.of(), List.of(), List.of(), null);

        var output = Generator.page(new Page(null, HOME, RUNTIME, List.of(HOME), List.of(HOME.blueprint(), badge)));

        var content = Hash.hex(".oa{color:red}\n".getBytes(StandardCharsets.UTF_8)).substring(0, 8);
        assertEquals("k3f9a." + content + ".css", output.stylesheet().file());
        assertEquals(".oa{color:red}\n", output.stylesheet().content());
        assertTrue(output.source().contains("urls.assets() + \"" + output.stylesheet().file() + "\""), output.source());
    }

    @Test
    void sharedConstantsOfAllComponentsOfThePage_areWrittenByTheShell() {
        var badge = new ComponentBlueprint("app.Badge", "Badge", "Badge.java", false, null, null,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(new SharedConstant("app.Forms", "EMAIL", AT)), List.of(), List.of(), null);

        var output = Generator.page(new Page(null, HOME, RUNTIME, List.of(HOME), List.of(HOME.blueprint(), badge)));

        assertTrue(output.source().contains("private static final Object C0 = Forms.EMAIL;\n"), output.source());
        assertTrue(output.source().contains("ctx.constant(\"app.Forms#EMAIL\", C0);\n"), output.source());
    }

    @Test
    void functionsOfAllComponentsOfThePage_areImportedByTheBundle_andTheirModulesArePreloaded() {
        var valid = new IsomorphicCall(VALID, "app.Forms", "valid", List.of(new VariableExpression("count", VariableKind.STATE, AT)), AT);
        var home = new Component(HOME.hash(), HOME.blueprint(), new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(
                new BoundElement("p", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), null, List.of(), valid))));

        var badge = new ComponentBlueprint("app.Badge", "Badge", "Badge.java", false, null, null,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(VALID, new JsExport("acme/charts.js", "draw"), VALID), List.of(), null);

        var output = Generator.page(new Page(null, home, RUNTIME, List.of(home), List.of(home.blueprint(), badge)));

        assertTrue(output.bundle().content().contains("} from \"./runtime.4f2a9c1e.js\";\nimport { draw as _x0 } from \"./js/acme/charts.js\";\nimport { valid as _x1 } from \"./js/acme/forms.js\";\n\n"), output.bundle().content());
        assertTrue(output.bundle().content().contains("u.effect(() => text(e0, _x1($count()) ?? null));"), output.bundle().content());
        assertEquals(List.of("acme/charts.js", "acme/forms.js"), output.modules());
        assertTrue(output.source().contains("urls.assets() + \"js/acme/charts.js\""), output.source());
        assertTrue(output.source().contains("urls.assets() + \"js/acme/forms.js\""), output.source());
        assertTrue(Generator.component(home, FieldAccess.DIRECT).source().contains("Forms.valid(self.count)"));
    }

    @Test
    void page_givesTheSameBytesForTheSameInput() {
        var input = new Page(null, HOME, RUNTIME, List.of(HOME), List.of(HOME.blueprint()));

        assertEquals(Generator.page(input), Generator.page(input));
    }
}
