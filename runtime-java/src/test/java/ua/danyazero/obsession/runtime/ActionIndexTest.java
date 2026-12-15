package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ActionIndexTest {

    private static final ActionIndex.Entry TASKS = new ActionIndex.Entry("k3f9a", "app.Tasks$$Actions");
    private static final ActionIndex.Entry HOME = new ActionIndex.Entry("m81qx", "app.ui.Home$$Actions");

    @Test
    void index_hasOnePropertyForEachComponent_sortedByTheHash() {
        assertEquals("""
                k3f9a=app.Tasks$$Actions
                m81qx=app.ui.Home$$Actions
                """, ActionIndex.write(List.of(HOME, TASKS)));
    }

    @Test
    void index_isReadBack() {
        assertEquals(List.of(TASKS, HOME), ActionIndex.read("test", ActionIndex.write(List.of(HOME, TASKS))));
        assertEquals(List.of(), ActionIndex.read("test", ""));
        assertEquals(List.of(TASKS), ActionIndex.read("test", "# actions\n\n  k3f9a = app.Tasks$$Actions\n"));
    }

    @Test
    void invalidComponent_isRejectedWithItsHash() {
        var upperCase = assertThrows(IllegalArgumentException.class, () -> ActionIndex.read("test", "K3F9A=app.Tasks$$Actions\n"));
        assertEquals("The action index 'test' has an invalid component 'K3F9A': the component hash 'K3F9A' is not valid", upperCase.getMessage());

        assertThrows(IllegalArgumentException.class, () -> ActionIndex.read("test", "k3f9a\n"));
        assertThrows(IllegalArgumentException.class, () -> ActionIndex.read("test", "k3f9a/add=app.Tasks$$Actions\n"));
        assertThrows(IllegalArgumentException.class, () -> ActionIndex.read("test", "k3f9a=app..Tasks\n"));
        assertThrows(IllegalArgumentException.class, () -> ActionIndex.read("test", "k3f9a=app.Tasks\\u00\n"));
    }
}
