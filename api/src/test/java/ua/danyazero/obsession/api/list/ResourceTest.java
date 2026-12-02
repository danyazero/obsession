package ua.danyazero.obsession.api.list;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ResourceTest {

    private final TaskService service = new TaskService();

    @Test
    void resource_holdsWhatTheLoaderReturns() {
        Resource<TaskData> tasks = Resource.of(service::getTasks, TaskData::id);

        assertEquals(service.saved, tasks);
    }

    @Test
    void resource_takesItsActionsOneByOne() {
        Resource<TaskData> tasks = Resource.of(service::getTasks, TaskData::id)
                .onCreate(service::create)
                .onUpdate(service::update)
                .onDelete(service::delete);

        assertEquals(2, tasks.size());
    }

    @Test
    void add_keepsTheItemTheServiceSaved() {
        Resource<TaskData> tasks = Resource.of(service::getTasks, TaskData::id).onCreate(service::create);

        tasks.add(new TaskData(0, "c"));

        assertEquals(new TaskData(3, "c"), tasks.getLast());
    }

    @Test
    void addWithoutOnCreate_isRefused() {
        Resource<TaskData> tasks = Resource.of(service::getTasks, TaskData::id);

        assertThrows(UnsupportedOperationException.class, () -> tasks.add(new TaskData(0, "c")));
        assertEquals(2, service.saved.size());
    }

    @Test
    void reload_readsTheLoaderAgain() {
        Resource<TaskData> tasks = Resource.of(service::getTasks, TaskData::id);
        service.saved.add(new TaskData(3, "c"));

        assertEquals(2, tasks.size());
        tasks.reload();

        assertEquals(3, tasks.size());
    }

    @Test
    void queries_showTheLoadedItems() {
        Resource<TaskData> tasks = Resource.of(service::getTasks, TaskData::id);

        assertEquals(List.of(new TaskData(2, "a")), tasks.where(it -> it.id() > 1));
        assertEquals(List.of(new TaskData(2, "a"), new TaskData(1, "b")), tasks.sortedBy(TaskData::data));
        assertEquals(List.of(new TaskData(2, "a"), new TaskData(1, "b")), tasks.reversed());
        assertEquals(1, tasks.count(it -> it.data().equals("b")));
    }

    @Test
    void query_cannotBeChanged() {
        Resource<TaskData> tasks = Resource.of(service::getTasks, TaskData::id).onCreate(service::create);

        assertThrows(UnsupportedOperationException.class, () -> tasks.reversed().add(new TaskData(0, "c")));
    }

    @Test
    void each_isOnlyForRender() {
        Resource<TaskData> tasks = Resource.of(service::getTasks, TaskData::id);

        assertThrows(UnsupportedOperationException.class, () -> tasks.each(TaskData::id, task -> null));
        assertThrows(UnsupportedOperationException.class, () -> tasks.each(task -> null));
    }

    record TaskData(int id, String data) { }

    static class TaskService {

        final List<TaskData> saved = new ArrayList<>(List.of(new TaskData(1, "b"), new TaskData(2, "a")));

        List<TaskData> getTasks() { return saved; }

        TaskData create(TaskData draft) {
            var created = new TaskData(saved.size() + 1, draft.data());
            saved.add(created);
            return created;
        }

        TaskData update(TaskData value) { return value; }

        void delete(TaskData value) { saved.remove(value); }
    }

}
