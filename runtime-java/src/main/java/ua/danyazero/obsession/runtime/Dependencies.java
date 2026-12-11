package ua.danyazero.obsession.runtime;

@FunctionalInterface
public interface Dependencies {

    <T> T get(Class<T> type);
}
