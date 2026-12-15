package ua.danyazero.obsession.runtime;

@FunctionalInterface
public interface Invoker {

    RunResult invoke(Arguments args, Dependencies dependencies) throws Exception;
}
