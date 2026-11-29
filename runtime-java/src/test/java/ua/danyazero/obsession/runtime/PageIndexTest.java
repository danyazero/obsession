package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class PageIndexTest {

    private static final PageIndex.Entry TASKS =
            new PageIndex.Entry("/tasks", "app.Tasks", "app.Tasks$$Page", "k3f9a.1c2d3e4f.js", "runtime.4f2a9c1e.js", null);
    private static final PageIndex.Entry HOME =
            new PageIndex.Entry("/", "app.Home", "app.Home$$Page", "m81qx.0a1b2c3d.js", "runtime.4f2a9c1e.js", "m81qx.9a8b7c6d.css");

    @Test
    void index_hasOneItemForEachPage_sortedByThePath() {
        assertEquals("""
                - path: /
                  page: app.Home
                  shell: app.Home$$Page
                  bundle: m81qx.0a1b2c3d.js
                  runtime: runtime.4f2a9c1e.js
                  stylesheet: m81qx.9a8b7c6d.css
                - path: /tasks
                  page: app.Tasks
                  shell: app.Tasks$$Page
                  bundle: k3f9a.1c2d3e4f.js
                  runtime: runtime.4f2a9c1e.js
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
                  stylesheet: -
                """;

        var e = assertThrows(IllegalArgumentException.class, () -> PageIndex.read("test", text));

        assertEquals("The page index 'test' has an invalid item: the bundle '../m81qx.0a1b2c3d.js' is not valid", e.getMessage());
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
                () -> new PageIndex.Entry("tasks", "app.Tasks", "app.Tasks$$Page", "a.js", "r.js", null));
        assertThrows(IllegalArgumentException.class,
                () -> new PageIndex.Entry("/tasks", "", "app.Tasks$$Page", "a.js", "r.js", null));
    }

    @Test
    void repeatedField_isRejected() {
        var e = assertThrows(IllegalArgumentException.class, () -> PageIndex.read("test", PageIndex.write(List.of(HOME)) + "  page: app.Tasks\n"));

        assertEquals("The page index 'test' has an invalid item: the field 'page' is repeated", e.getMessage());
    }
}
