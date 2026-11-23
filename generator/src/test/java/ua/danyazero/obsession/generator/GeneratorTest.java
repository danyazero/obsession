package ua.danyazero.obsession.generator;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.generator.js.JsBundle;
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

    private static final JsBundle.Component HOME = new JsBundle.Component(
            new ComponentBlueprint("app.Home", "Home", "Home.java", true, new PageConfig("Home", "en"),
                    List.of(new StateField("count", "int", null)), List.of(), List.of(), List.of(), null),
            "k3f9a",
            new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(
                    new BoundElement("button", TagKind.NORMAL, new Address(0), List.of(), List.of(), List.of(), List.of(),
                            new BinaryExpression(new LiteralExpression("n=", LiteralKind.STRING, AT), BinaryOperator.ADD,
                                    new VariableExpression("count", VariableKind.STATE, AT), AT)))));

    @Test
    void component_givesTheRendererInThePackageOfTheComponent() {
        var output = Generator.component(new ComponentInput(HOME.blueprint(), HOME.hash(), HOME.plan()));

        assertEquals(new ClassName("app", "Home$$Renderer"), output.renderer());
        assertTrue(output.source().startsWith("package app;\n"), output.source());
        assertTrue(output.source().contains("public final class Home$$Renderer {"), output.source());
    }

    @Test
    void page_namesTheBundleWithThePageHashAndTheContentHash() {
        var output = Generator.page(new PageInput("app.Home", RUNTIME, List.of(HOME)));

        var content = Hash.hex(output.bundle().getBytes(StandardCharsets.UTF_8)).substring(0, 8);
        assertEquals("k3f9a." + content + ".js", output.bundleFile());
        assertTrue(output.bundle().contains("} from \"./runtime.4f2a9c1e.js\";"), output.bundle());
    }

    @Test
    void page_givesTheShellWithTheNamesOfTheBundleAndTheRuntime() {
        var output = Generator.page(new PageInput("app.Home", RUNTIME, List.of(HOME)));

        assertEquals(new ClassName("app", "Home$$Page"), output.shell());
        assertTrue(output.source().contains("assets + \"" + output.bundleFile() + "\""), output.source());
        assertTrue(output.source().contains("assets + \"runtime.4f2a9c1e.js\""), output.source());
    }

    @Test
    void page_givesTheSameBytesForTheSameInput() {
        var input = new PageInput("app.Home", RUNTIME, List.of(HOME));

        assertEquals(Generator.page(input), Generator.page(input));
    }

    @Test
    void pageThatIsNotInItsClosure_isRejected() {
        var input = new PageInput("app.Other", RUNTIME, List.of(HOME));

        assertThrows(IllegalArgumentException.class, () -> Generator.page(input));
    }
}
