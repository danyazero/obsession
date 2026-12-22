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
        assertEquals(List.of(A, B, C), tasks);
    }

    @Test
    void of_acceptsNothing() {
        assertEquals(List.of(), ReactiveList.of());
    }

    @Test
    void list_neverHoldsNull() {
        var tasks = ReactiveList.of(A, B);
        var withNull = Arrays.asList(C, null);

        assertThrows(NullPointerException.class, () -> ReactiveList.of(A, null));
        assertThrows(NullPointerException.class, () -> ReactiveList.copyOf(withNull));
        assertThrows(NullPointerException.class, () -> tasks.add(null));
        assertThrows(NullPointerException.class, () -> tasks.add(0, null));
        assertThrows(NullPointerException.class, () -> tasks.set(0, null));
        assertThrows(NullPointerException.class, () -> tasks.addAll(withNull));
        assertThrows(NullPointerException.class, () -> tasks.addAll(0, withNull));
        assertThrows(NullPointerException.class, () -> tasks.replaceAll(it -> null));
        assertThrows(NullPointerException.class, () -> tasks.listIterator().add(null));
        assertEquals(List.of(A, B), tasks);
    }

    @Test
    void copyOf_isACopy_andANullCollectionIsAnEmptyList() {
        var source = new ArrayList<>(List.of(A));
        var tasks = ReactiveList.copyOf(source);
        source.add(B);

        assertEquals(List.of(A), tasks);
        assertEquals(List.of(), ReactiveList.copyOf(null));
    }

    @Test
    void stages_giveNewLists_andLeaveTheSource() {
        var tasks = ReactiveList.of(A, B, C);

        assertEquals(List.of(A, C), tasks.where(Task::done));
        assertEquals(List.of(B, A, C), tasks.sortedBy(Task::title));
        assertEquals(List.of(C, B, A), tasks.reversed());
        assertEquals(List.of(C, A), tasks.where(Task::done).sortedBy(Task::title).reversed());
        assertEquals(List.of(A, B, C), tasks);
    }

    @Test
    void count_isTheNumberOfItemsThatMatch() {
        assertEquals(2, ReactiveList.of(A, B, C).count(Task::done));
    }

    @Test
    void each_worksOnlyInRender() {
        var tasks = ReactiveList.of(A);

        assertThrows(UnsupportedOperationException.class, () -> tasks.each(Task::id, task -> null));
        assertThrows(UnsupportedOperationException.class, () -> tasks.each(task -> null));
    }
}
