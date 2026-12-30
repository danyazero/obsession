package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class PageIndexTest {

    private static final PageEntry TASKS =
            new PageEntry("/tasks", "app.Tasks", "app.Tasks$$Page", "k3f9a.1c2d3e4f.js", "runtime.4f2a9c1e.js", List.of(), null);
    private static final PageEntry HOME =
            new PageEntry("/", "app.Home", "app.Home$$Page", "m81qx.0a1b2c3d.js", "runtime.4f2a9c1e.js", List.of("acme-charts/charts.js", "acme-forms/validators.js"), "m81qx.9a8b7c6d.css");

    @Test
    void index_hasOneItemForEachPage_sortedByThePath() {
        assertEquals("""
                - path: /
                  page: app.Home
                  shell: app.Home$$Page
                  bundle: m81qx.0a1b2c3d.js
                  runtime: runtime.4f2a9c1e.js
                  modules: acme-charts/charts.js, acme-forms/validators.js
                  stylesheet: m81qx.9a8b7c6d.css
                - path: /tasks
                  page: app.Tasks
                  shell: app.Tasks$$Page
                  bundle: k3f9a.1c2d3e4f.js
                  runtime: runtime.4f2a9c1e.js
                  modules: -
                  stylesheet: -
                """, PageIndex.write(List.of(TASKS, HOME))
        );
    }

    @Test
    void index_isReadBack() {
        assertEquals(List.of(HOME, TASKS), PageIndex.read("test", PageIndex.write(List.of(TASKS, HOME))));
        assertEquals(List.of(), PageIndex.read("test", ""));
    }

    @Test
    void fileWithAPath_isRejected() {
        var text = """
                - path: /
                  page: app.Home
                  shell: app.Home$$Page
                  bundle: ../m81qx.0a1b2c3d.js
                  runtime: runtime.4f2a9c1e.js
                  modules: -
                  stylesheet: -
                """;

        var e = assertThrows(IllegalArgumentException.class, () -> PageIndex.read("test", text));

        assertEquals("The page index 'test' has an invalid item: the bundle '../m81qx.0a1b2c3d.js' is not valid", e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = { "charts.js", "../charts.js", "acme/lib/charts.js", "acme/charts.css", "acme/a.js,acme/b.js", "" })
    void moduleWithoutAGroupAndAFile_isRejected(String module) {
        var text = PageIndex.write(List.of(TASKS)).replace("modules: -", "modules: " + module);

        var e = assertThrows(IllegalArgumentException.class, () -> PageIndex.read("test", text));

        assertEquals("The page index 'test' has an invalid item: the module '" + module + "' is not valid", e.getMessage());
    }

    @Test
    void itemWithoutAField_isRejected() {
        var text = """
                - path: /
                  page: app.Home
                  shell: app.Home$$Page
                  bundle: m81qx.0a1b2c3d.js
                  stylesheet: -
                """;

        var e = assertThrows(IllegalArgumentException.class, () -> PageIndex.read("test", text));

        assertEquals("The page index 'test' has an invalid item: the item has no field 'runtime'", e.getMessage());
    }

    @Test
    void lineWithoutAColon_isRejected() {
        var text = """
                - path: /
                  page app.Home
                """;

        assertThrows(IllegalArgumentException.class, () -> PageIndex.read("test", text));
    }

    @Test
    void pathWithoutASlash_andAnEmptyClass_areRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new PageEntry("tasks", "app.Tasks", "app.Tasks$$Page", "a.js", "r.js", List.of(), null));
        assertThrows(IllegalArgumentException.class,
                () -> new PageEntry("/tasks", "", "app.Tasks$$Page", "a.js", "r.js", List.of(), null));
    }

    @Test
    void repeatedField_isRejected() {
        var e = assertThrows(IllegalArgumentException.class, () -> PageIndex.read("test", PageIndex.write(List.of(HOME)) + "  page: app.Tasks\n"));

        assertEquals("The page index 'test' has an invalid item: the field 'page' is repeated", e.getMessage());
    }
}
