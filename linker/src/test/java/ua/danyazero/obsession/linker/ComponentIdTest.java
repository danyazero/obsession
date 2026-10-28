package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

public class ComponentIdTest {

    @Test
    void id_hasTheDocumentedShape() {
        for (int i = 0; i < 2000; i++) {
            var id = ComponentId.of("app.ui.C" + i);

            assertTrue(id.matches("[a-z][a-z2-7]{5}"), id);
            assertEquals(ComponentId.LENGTH, id.length());
        }
    }

    @Test
    void id_isTheSameEveryTime() {
        assertEquals(ComponentId.of("app.ui.Badge"), ComponentId.of("app.ui.Badge"));
    }

    @Test
    void id_dependsOnTheWholeName() {
        assertNotEquals(ComponentId.of("app.ui.Badge"), ComponentId.of("app.ui.Badge2"));
        assertNotEquals(ComponentId.of("app.ui.Badge"), ComponentId.of("app.Badge"));
    }

    @Test
    void id_isPinned() {
        assertEquals("vb5h5l", ComponentId.of("app.ui.Badge"));
    }

    @Test
    void id_usesEveryFirstLetter() {
        var letters = new HashSet<Character>();
        for (int i = 0; i < 5000; i++) letters.add(ComponentId.of("app.C" + i).charAt(0));

        assertEquals(26, letters.size());
    }

    @Test
    void ids_ofManyNames_rarelyCollide() {
        var ids = new HashSet<String>();
        for (int i = 0; i < 10_000; i++) ids.add(ComponentId.of("app.ui.C" + i));

        assertTrue(ids.size() >= 9_998, "distinct ids: " + ids.size());
    }
}
