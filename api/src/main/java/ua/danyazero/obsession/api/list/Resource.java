package ua.danyazero.obsession.api.list;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public interface Resource<T> extends ReactiveList<T> {

    static <T, K> KeyedResource<T, K> of(Supplier<? extends List<T>> loader, Function<? super T, ? extends K> key) {
        return new LoadedResource<>(loader, key);
    }

    @ListActions(ListActions.Kind.RELOAD)
    void reload();
}
