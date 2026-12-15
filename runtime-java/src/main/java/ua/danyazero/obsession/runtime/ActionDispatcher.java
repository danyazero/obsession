package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.action.ErrorDetails;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ActionDispatcher {

    private static final System.Logger LOGGER = System.getLogger(ActionDispatcher.class.getName());

    private final Map<String, Map<String, Invoker>> components;

    private ActionDispatcher(Map<String, Map<String, Invoker>> components) {
        this.components = components;
    }

    public static ActionDispatcher load(ClassLoader loader) throws IOException {
        var components = new HashMap<String, Map<String, Invoker>>();
        var sources = new HashMap<String, String>();
        for (var url : Collections.list(loader.getResources(ActionIndex.FILE))) {
            var index = url.toString();

            for (var entry : entries(index, indexContent(url))) {
                var previous = sources.putIfAbsent(entry.hash(), index);
                if (previous != null) {
                    throw new IllegalStateException("The component " + entry.hash() + " is in the action index more than one time ("
                                                    + previous + ", " + index + "). Two modules have the same component.");
                }
                components.put(entry.hash(), getInvokersByType(loader, entry.type(), index));
            }
        }

        return new ActionDispatcher(components);
    }

    public ActionResponse dispatch(String hash, ActionRequest request, Dependencies dependencies) {
        var component = components.get(hash);
        if (component == null) {
            throw new ActionNotFoundException("The component " + hash + " has no actions");
        }
        var invokers = new ArrayList<Invoker>();
        for (var run : request.runs()) {
            var invoker = component.get(run.action());
            if (invoker == null) {
                throw new ActionNotFoundException("The component " + hash + " has no action " + run.action());
            }
            invokers.add(invoker);
        }

        var written = new HashMap<String, Object>();
        var results = new ArrayList<RunResult>();
        for (int i = 0; i < invokers.size(); i++) {
            var args = new RunArguments(request.runs().get(i).args(), written);

            try {
                var result = invokers.get(i).invoke(args, dependencies);
                if (result instanceof RunResult.Written(var key, var value)) {
                    written.put(key, value);
                }
                results.add(result);
            } catch (Exception e) {
                if (e == args.failure()) throw args.failure();
                if (e instanceof InterruptedException) Thread.currentThread().interrupt();

                return new ActionResponse(results, new ActionResponse.Failure(incident(hash + "/" + request.runs().get(i).action(), e), e));
            }
        }

        return new ActionResponse(results, null);
    }

    private static UUID incident(String action, Exception exception) {
        var id = UUID.randomUUID();
        if (exception instanceof ErrorDetails<?>) {
            LOGGER.log(System.Logger.Level.INFO, "The action " + action + " ended with " + exception + ", incident " + id);
        } else {
            LOGGER.log(System.Logger.Level.ERROR, "The action " + action + " failed, incident " + id, exception);
        }

        return id;
    }

    private static Map<String, Invoker> getInvokersByType(ClassLoader loader, String type, String index) {
        try {
            var actions = (Actions) Class.forName(type, true, loader).getConstructor().newInstance();
            return actions.invokers();
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            throw new IllegalStateException("The action class " + type + " (from " + index + ") cannot be created. "
                                            + "Build the module of this component again.", e);
        }
    }

    private static String indexContent(URL url) throws IOException {
        try (var in = url.openStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static List<ActionIndex.Entry> entries(String index, String content) {
        try {
            return ActionIndex.read(index, content);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(e.getMessage() + ". Build the module of this index again.", e);
        }
    }
}
