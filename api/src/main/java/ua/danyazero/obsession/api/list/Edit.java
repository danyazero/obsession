package ua.danyazero.obsession.api.list;

import java.util.function.Function;

public interface Edit<T> {

    <V> Edit<T> with(Function<T, V> field, V value);

    T value();

    void save();
}
