package ua.danyazero.obsession.spring.actions;

import ua.danyazero.obsession.runtime.Actions;
import ua.danyazero.obsession.runtime.Arguments;
import ua.danyazero.obsession.runtime.Dependencies;
import ua.danyazero.obsession.runtime.Invoker;
import ua.danyazero.obsession.runtime.RunResult;

import java.util.Map;

public final class Notes$$Actions implements Actions {

    @Override
    public Map<String, Invoker> invokers() {
        return Map.of(
                "add", Notes$$Actions::add$invoke,
                "twice.2", Notes$$Actions::twice$2$invoke,
                "fail.3", Notes$$Actions::fail$3$invoke,
                "reject.4", Notes$$Actions::reject$4$invoke);
    }

    private static int add(NoteService notes$, String title$) {
        return notes$.add(title$);
    }

    private static RunResult add$invoke(Arguments args, Dependencies dependencies) {
        return new RunResult.Written("length", add(dependencies.get(NoteService.class), args.get("title", String.class)));
    }

    private static int twice$2(int length$) {
        return length$ * 2;
    }

    private static RunResult twice$2$invoke(Arguments args, Dependencies dependencies) {
        return new RunResult.Value(twice$2(args.get("length", int.class)));
    }

    private static void fail$3(NoteService notes$) {
        notes$.fail();
    }

    private static RunResult fail$3$invoke(Arguments args, Dependencies dependencies) {
        fail$3(dependencies.get(NoteService.class));
        return RunResult.NONE;
    }

    private static void reject$4(NoteService notes$, String title$) {
        notes$.reject(title$);
    }

    private static RunResult reject$4$invoke(Arguments args, Dependencies dependencies) {
        reject$4(dependencies.get(NoteService.class), args.get("title", String.class));
        return RunResult.NONE;
    }
}
