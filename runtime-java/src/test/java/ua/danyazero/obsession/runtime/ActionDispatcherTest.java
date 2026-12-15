package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class ActionDispatcherTest {

    private static final String TASKS = ActionDispatcherTest.Tasks.class.getName();
    private static final String INDEX = "k3f9a=" + TASKS + "\n";

    @TempDir
    Path directory;

    private final List<String> done = new ArrayList<>();
    private final Dependencies dependencies = new Dependencies() {
        @Override
        public <T> T get(Class<T> type) {
            return type.cast(done);
        }
    };

    @Test
    void runs_areDoneInTheirOrder_andALaterRunReadsWhatAnEarlierOneWrote() throws IOException {
        var dispatcher = ActionDispatcher.load(loader(INDEX));

        var response = dispatcher.dispatch("k3f9a", request(
                run("add", Map.of("count", 1, "step", 2)),
                run("add.2", Map.of("step", 10)),
                run("read.3", Map.of("count", 100))
        ), dependencies);

        assertEquals(List.of(
                new RunResult.Written("count", 3),
                new RunResult.Written("count", 13),
                new RunResult.Value(13)
        ), response.results());
        assertNull(response.failure());
        assertEquals(List.of("add", "add.2", "read.3"), done);
    }

    @Test
    void exceptionOfARun_endsTheRequest_withTheResultsOfTheEarlierRuns() throws IOException {
        var dispatcher = ActionDispatcher.load(loader(INDEX));

        var response = dispatcher.dispatch("k3f9a", request(
                run("add", Map.of("count", 1, "step", 2)),
                run("fail.4", Map.of()),
                run("add.2", Map.of("step", 10))
        ), dependencies);

        assertEquals(List.of(new RunResult.Written("count", 3)), response.results());
        assertEquals("No more tasks", response.failure().getMessage());
        assertEquals(List.of("add", "fail.4"), done);
    }

    @Test
    void interruptedRun_endsTheRequest_andKeepsTheInterrupt() throws IOException {
        var dispatcher = ActionDispatcher.load(loader(INDEX));

        var response = dispatcher.dispatch("k3f9a", request(run("wait.5", Map.of())), dependencies);

        assertInstanceOf(InterruptedException.class, response.failure());
        assertTrue(Thread.interrupted());
    }

    @Test
    void unknownComponentOrAction_doesNoRun() throws IOException {
        var dispatcher = ActionDispatcher.load(loader(INDEX));

        var action = assertThrows(ActionNotFoundException.class, () -> dispatcher.dispatch("k3f9a", request(
                run("add", Map.of("count", 1, "step", 2)),
                run("remove", Map.of())
        ), dependencies));
        assertEquals("The component k3f9a has no action remove", action.getMessage());
        assertThrows(ActionNotFoundException.class,
                () -> dispatcher.dispatch("m81qx", request(run("add", Map.of())), dependencies));
        assertEquals(List.of(), done);
    }

    @Test
    void missingArgument_isAnInvalidRequest_alsoAfterAnEarlierRun() throws IOException {
        var dispatcher = ActionDispatcher.load(loader(INDEX));

        assertThrows(InvalidRequestException.class, () -> dispatcher.dispatch("k3f9a", request(
                run("read.3", Map.of("count", 1)),
                run("add", Map.of("count", 1))
        ), dependencies));
        assertEquals(List.of("read.3"), done);
    }

    @Test
    void invalidRequestException_ofTheActionItself_isAnError() throws IOException {
        var dispatcher = ActionDispatcher.load(loader(INDEX));

        var response = dispatcher.dispatch("k3f9a", request(run("fail.4", Map.of("invalid", true))), dependencies);

        assertInstanceOf(InvalidRequestException.class, response.failure());
    }

    @Test
    void sameComponentInTwoIndexes_stopsTheStart() {
        var error = assertThrows(IllegalStateException.class, () -> ActionDispatcher.load(loader(INDEX, INDEX)));

        assertTrue(error.getMessage().startsWith("The component k3f9a is in the action index more than one time"), error.getMessage());
    }

    @Test
    void classThatIsNotAnActionsClass_orAnInvalidIndex_stopsTheStart() {
        var notActions = assertThrows(IllegalStateException.class,
                () -> ActionDispatcher.load(loader("k3f9a=java.lang.String\n")));
        assertInstanceOf(ClassCastException.class, notActions.getCause());

        var missing = assertThrows(IllegalStateException.class,
                () -> ActionDispatcher.load(loader("k3f9a=app.Missing$$Actions\n")));
        assertInstanceOf(ClassNotFoundException.class, missing.getCause());

        var invalid = assertThrows(IllegalStateException.class, () -> ActionDispatcher.load(loader("k3f9a/add=" + TASKS + "\n")));
        assertTrue(invalid.getMessage().endsWith("Build the module of this index again."), invalid.getMessage());
    }

    @Test
    void noIndex_givesADispatcherWithoutActions() throws IOException {
        var dispatcher = ActionDispatcher.load(loader());

        assertThrows(ActionNotFoundException.class,
                () -> dispatcher.dispatch("k3f9a", request(run("add", Map.of())), dependencies));
    }

    private ClassLoader loader(String... indexes) throws IOException {
        var urls = new URL[indexes.length];
        for (int i = 0; i < indexes.length; i++) {
            var file = directory.resolve("module" + i).resolve(ActionIndex.FILE);
            Files.createDirectories(file.getParent());
            Files.writeString(file, indexes[i]);
            urls[i] = directory.resolve("module" + i).toUri().toURL();
        }

        return new URLClassLoader(urls, getClass().getClassLoader());
    }

    private static ActionRequest request(ActionRequest.Run... runs) {
        return new ActionRequest(List.of(runs));
    }

    private static ActionRequest.Run run(String action, Map<String, Object> args) {
        return new ActionRequest.Run(action, new MapArguments(args));
    }

    private record MapArguments(Map<String, Object> values) implements Arguments {

        @Override
        @SuppressWarnings("unchecked")
        public <T> T get(String key, Type type) {
            if (!values.containsKey(key)) throw new InvalidRequestException("The request has no argument " + key);

            return (T) values.get(key);
        }
    }

    public static final class Tasks implements Actions {

        @Override
        public Map<String, Invoker> invokers() {
            var invokers = new HashMap<String, Invoker>();
            invokers.put("add", (args, dependencies) -> add("add", args, dependencies));
            invokers.put("add.2", (args, dependencies) -> add("add.2", args, dependencies));
            invokers.put("read.3", Tasks::read$3$invoke);
            invokers.put("fail.4", Tasks::fail$4$invoke);
            invokers.put("wait.5", Tasks::wait$5$invoke);

            return invokers;
        }

        @SuppressWarnings("unchecked")
        private static RunResult add(String name, Arguments args, Dependencies dependencies) {
            int count = args.get("count", int.class);
            int step = args.get("step", int.class);
            dependencies.get(List.class).add(name);

            return new RunResult.Written("count", count + step);
        }

        @SuppressWarnings("unchecked")
        private static RunResult read$3$invoke(Arguments args, Dependencies dependencies) {
            int count = args.get("count", int.class);
            dependencies.get(List.class).add("read.3");

            return new RunResult.Value(count);
        }

        @SuppressWarnings("unchecked")
        private static RunResult fail$4$invoke(Arguments args, Dependencies dependencies) {
            dependencies.get(List.class).add("fail.4");
            if (hasInvalid(args)) throw new InvalidRequestException("Not valid");

            throw new IllegalStateException("No more tasks");
        }

        private static boolean hasInvalid(Arguments args) {
            try {
                return args.get("invalid", boolean.class);
            } catch (InvalidRequestException e) {
                return false;
            }
        }

        private static RunResult wait$5$invoke(Arguments args, Dependencies dependencies) throws InterruptedException {
            throw new InterruptedException("Stopped");
        }
    }
}
