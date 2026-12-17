package ua.danyazero.obsession.blueprint;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

public class HashIdTest {

    @Test
    void id_hasTheDocumentedShape() {
        for (int i = 0; i < 2000; i++) {
            var id = Hash.id("app.ui.C" + i);

            assertTrue(id.matches("[a-z][a-z2-7]{5}"), id);
            assertEquals(Hash.ID_LENGTH, id.length());
        }
    }

    @Test
    void id_isTheSameEveryTime() {
        assertEquals(Hash.id("app.ui.Badge"), Hash.id("app.ui.Badge"));
    }

    @Test
    void id_dependsOnTheWholeName() {
        assertNotEquals(Hash.id("app.ui.Badge"), Hash.id("app.ui.Badge2"));
        assertNotEquals(Hash.id("app.ui.Badge"), Hash.id("app.Badge"));
    }

    @Test
    void id_isPinned() {
        assertEquals("vb5h5l", Hash.id("app.ui.Badge"));
    }

    @Test
    void id_usesEveryFirstLetter() {
        var letters = new HashSet<Character>();
        for (int i = 0; i < 5000; i++) letters.add(Hash.id("app.C" + i).charAt(0));

        assertEquals(26, letters.size());
    }

    @Test
    void ids_ofManyNames_rarelyCollide() {
        var ids = new HashSet<String>();
        for (int i = 0; i < 10_000; i++) ids.add(Hash.id("app.ui.C" + i));

        assertTrue(ids.size() >= 9_998, "distinct ids: " + ids.size());
    }
}
