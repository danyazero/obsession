package ua.danyazero.obsession.api.list;

import java.util.function.Consumer;
import java.util.function.UnaryOperator;

public interface KeyedResource<T, K> extends Resource<T> {

    KeyedResource<T, K> onCreate(UnaryOperator<T> create);

    KeyedResource<T, K> onUpdate(UnaryOperator<T> update);

    KeyedResource<T, K> onDelete(Consumer<T> delete);
}
