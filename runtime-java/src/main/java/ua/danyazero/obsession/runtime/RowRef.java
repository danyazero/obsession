package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.list.Edit;
import ua.danyazero.obsession.api.list.Ref;

import java.util.function.Function;

final class RowRef<T> implements Ref<T> {

    private final T item;
    private final int index;
    private final int size;

    RowRef(T item, int index, int size) {
        this.item = item;
        this.index = index;
        this.size = size;
    }

    @Override
    public T get() {
        return item;
    }

    @Override
    public <V> void set(Function<T, V> field, V value) {
        throw browserOnly();
    }

    @Override
    public Edit<T> edit() {
        throw browserOnly();
    }

    @Override
    public void update(T value) {
        throw browserOnly();
    }

    @Override
    public void remove() {
        throw browserOnly();
    }

    @Override
    public boolean isPending() {
        return false;
    }

    @Override
    public String error() {
        return null;
    }

    @Override
    public int index() {
        return index;
    }

    @Override
    public boolean isFirst() {
        return index == 0;
    }

    @Override
    public boolean isLast() {
        return index == size - 1;
    }

    private static UnsupportedOperationException browserOnly() {
        return new UnsupportedOperationException("A row changes its list only in the browser");
    }
}
