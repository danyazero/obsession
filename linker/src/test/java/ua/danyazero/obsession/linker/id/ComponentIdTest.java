package ua.danyazero.obsession.linker.id;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

public class ComponentIdTest {

    @Test
    void id_hasTheDocumentedShape() {
        for (int i = 0; i < 2000; i++) {
            var id = IdStage.componentId("app.ui.C" + i);

            assertTrue(id.matches("[a-z][a-z2-7]{5}"), id);
            assertEquals(IdStage.ID_LENGTH, id.length());
        }
    }

    @Test
    void id_isTheSameEveryTime() {
        assertEquals(IdStage.componentId("app.ui.Badge"), IdStage.componentId("app.ui.Badge"));
    }

    @Test
    void id_dependsOnTheWholeName() {
        assertNotEquals(IdStage.componentId("app.ui.Badge"), IdStage.componentId("app.ui.Badge2"));
        assertNotEquals(IdStage.componentId("app.ui.Badge"), IdStage.componentId("app.Badge"));
    }

    @Test
    void id_isPinned() {
        assertEquals("vb5h5l", IdStage.componentId("app.ui.Badge"));
    }

    @Test
    void id_usesEveryFirstLetter() {
        var letters = new HashSet<Character>();
        for (int i = 0; i < 5000; i++) letters.add(IdStage.componentId("app.C" + i).charAt(0));

        assertEquals(26, letters.size());
    }

    @Test
    void ids_ofManyNames_rarelyCollide() {
        var ids = new HashSet<String>();
        for (int i = 0; i < 10_000; i++) ids.add(IdStage.componentId("app.ui.C" + i));

        assertTrue(ids.size() >= 9_998, "distinct ids: " + ids.size());
    }
}
