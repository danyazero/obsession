package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.expression.CallbackCall;
import ua.danyazero.obsession.blueprint.expression.ServerRun;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

final class ServerCalls {

    private final Map<String, String> hashes;
    private final Map<Integer, List<ServerRun>> requests = new TreeMap<>();

    ServerCalls(Map<String, String> hashes, List<ServerRun> runs) {
        this.hashes = hashes;
        for (var run : runs) {
            var request = requests.computeIfAbsent(run.request(), ignored -> new ArrayList<>());
            if (!request.contains(run)) request.add(run);
        }
        for (var entry : requests.entrySet()) {
            var request = entry.getValue();
            request.sort(Comparator.comparingInt(ServerRun::index));
            for (int i = 0; i < request.size(); i++) {
                if (request.get(i).index() != i) {
                    throw new IllegalArgumentException("The request " + entry.getKey() + " of the handler has no run at the position " + i + ": " + request);
                }
                if (!request.get(i).owner().equals(request.getFirst().owner())) {
                    throw new IllegalArgumentException("The runs of the request " + entry.getKey() + " have more than one owner: " + request);
                }
            }
        }
    }

    static String name(int request) {
        return "r$" + request;
    }

    Set<Integer> requests() {
        return requests.keySet();
    }

    List<ServerRun> request(int request) {
        return requests.get(request);
    }

    String hash(int request) {
        var owner = requests.get(request).getFirst().owner();
        var hash = hashes.get(owner);
        if (hash == null) {
            throw new IllegalArgumentException("The closure has no component " + owner + ", and a server run uses it");
        }

        return hash;
    }

    static String result(ServerRun run) {
        return "v$" + run.request() + "_" + run.index();
    }

    static String result(CallbackCall helper) {
        var first = ServerRuns.in(helper.callback()).getFirst();

        return "h$" + first.request() + "_" + first.index();
    }
}
