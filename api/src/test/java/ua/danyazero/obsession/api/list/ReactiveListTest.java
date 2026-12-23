package ua.danyazero.obsession.api.list;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ReactiveListTest {

    record Task(int id, String title, boolean done) { }

    private static final Task A = new Task(1, "b", true);
    private static final Task B = new Task(2, "a", false);
    private static final Task C = new Task(3, "c", true);

    @Test
    void of_holdsTheItemsInTheirOrder_andCanChange() {
        var tasks = ReactiveList.of(A, B);

        assertTrue(tasks.add(C));
        assertEquals(List.of(A, B, C), tasks.toList());
    }

    @Test
    void of_acceptsNothing() {
        assertEquals(List.of(), ReactiveList.of().toList());
    }

    @Test
    void list_neverHoldsNull() {
        var tasks = ReactiveList.of(A, B);
        var withNull = Arrays.asList(C, null);

        assertThrows(NullPointerException.class, () -> ReactiveList.of(A, null));
        assertThrows(NullPointerException.class, () -> ReactiveList.copyOf(withNull));
        assertThrows(NullPointerException.class, () -> tasks.add(null));
        assertEquals(List.of(A, B), tasks.toList());
    }

    @Test
    void copyOf_isACopy_andANullCollectionIsAnEmptyList() {
        var source = new ArrayList<>(List.of(A));
        var tasks = ReactiveList.copyOf(source);
        source.add(B);

        assertEquals(List.of(A), tasks.toList());
        assertEquals(List.of(), ReactiveList.copyOf(null).toList());
    }

    @Test
    void stages_giveNewLists_andLeaveTheSource() {
        var tasks = ReactiveList.of(A, B, C);

        assertEquals(List.of(A, C), tasks.where(Task::done).toList());
        assertEquals(List.of(B, A, C), tasks.sortedBy(Task::title).toList());
        assertEquals(List.of(C, B, A), tasks.reversed().toList());
        assertEquals(List.of(C, A), tasks.where(Task::done).sortedBy(Task::title).reversed().toList());
        assertEquals(List.of(A, B, C), tasks.toList());
    }

    @Test
    void clear_removesAllTheItems_andRemoveIf_removesTheItemsThatMatch() {
        var tasks = ReactiveList.of(A, B, C);

        assertTrue(tasks.removeIf(Task::done));
        assertEquals(List.of(B), tasks.toList());
        assertFalse(tasks.removeIf(Task::done));
        tasks.clear();
        assertEquals(List.of(), tasks.toList());
    }

    @Test
    void count_isTheNumberOfItemsThatMatch() {
        assertEquals(2, ReactiveList.of(A, B, C).count(Task::done));
    }

    @Test
    void list_isNotAJavaList_andGivesItsItemsOnlyToRead() {
        var tasks = ReactiveList.of(A, B);
        var iterator = tasks.iterator();
        iterator.next();

        assertFalse(List.class.isAssignableFrom(ReactiveList.class));
        assertThrows(UnsupportedOperationException.class, iterator::remove);
        assertThrows(UnsupportedOperationException.class, () -> tasks.toList().add(C));
        assertEquals(List.of(A, B), tasks.toList());
    }

    @Test
    void lists_withTheSameItems_areEqual() {
        assertEquals(ReactiveList.of(A, B), ReactiveList.copyOf(List.of(A, B)));
        assertEquals(ReactiveList.of(A, B).hashCode(), ReactiveList.copyOf(List.of(A, B)).hashCode());
        assertNotEquals(ReactiveList.of(A, B), ReactiveList.of(B, A));
        assertNotEquals(ReactiveList.of(A, B), List.of(A, B));
        assertEquals("[" + A + ", " + B + "]", ReactiveList.of(A, B).toString());
    }

    @Test
    void each_worksOnlyInRender() {
        var tasks = ReactiveList.of(A);

        assertThrows(UnsupportedOperationException.class, () -> tasks.each(Task::id, task -> null));
        assertThrows(UnsupportedOperationException.class, () -> tasks.each(task -> null));
    }
}
