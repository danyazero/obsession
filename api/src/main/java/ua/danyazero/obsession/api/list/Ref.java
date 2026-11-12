package ua.danyazero.obsession.api.list;

import java.util.function.Function;

public interface Ref<T> {

    T get();

    <V> void set(Function<T, V> field, V value);

    Edit<T> edit();

    void update(T value);

    void remove();

    boolean isPending();

    String error();

    int index();

    boolean isFirst();

    boolean isLast();
}
