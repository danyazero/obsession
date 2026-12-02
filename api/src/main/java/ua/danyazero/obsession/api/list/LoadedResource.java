package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.Element;

import java.util.*;
import java.util.function.*;

class LoadedResource<T, K> extends AbstractList<T> implements KeyedResource<T, K> {
    private final Supplier<? extends List<T>> loader;
    private final Function<? super T, ? extends K> key;

    private List<T> items;
    private UnaryOperator<T> create;
    private UnaryOperator<T> update;
    private Consumer<T> delete;

    LoadedResource(
            Supplier<? extends List<T>> loader,
            Function<? super T, ? extends K> key
    ) {
        this.loader = Objects.requireNonNull(loader, "loader");
        this.key = Objects.requireNonNull(key, "key");
        this.items = new ArrayList<>(loader.get());
    }

    @Override
    public KeyedResource<T, K> onCreate(UnaryOperator<T> create) {
        this.create = create;
        return this;
    }

    @Override
    public KeyedResource<T, K> onUpdate(UnaryOperator<T> update) {
        this.update = update;
        return this;
    }

    @Override
    public KeyedResource<T, K> onDelete(Consumer<T> delete) {
        this.delete = delete;
        return this;
    }

    @Override
    public ReactiveEach<T> each(Function<? super T, ?> key, Function<? super Ref<T>, ? extends Element> factory) {
        throw new UnsupportedOperationException("each(...) is compiled into the page, so it is can be invoked only in render()");
    }

    @Override
    public ReactiveEach<T> each(Function<? super Ref<T>, ? extends Element> factory) {
        throw new UnsupportedOperationException("each(...) is compiled into the page, so it is can be invoked only in render()");
    }

    @Override
    public ReactiveList<T> where(Predicate<? super T> predicate) {
        return shown(items.stream().filter(predicate).toList());
    }

    @Override
    public T get(int index) {
        return items.get(index);
    }

    @Override
    public boolean add(T value) {
        if (create == null) {
            throw new UnsupportedOperationException("This resource cannot add an item: give it onCreate(...)");
        }

        return items.add(create.apply(value));
    }

    @Override
    public <F extends Comparable<? super F>> ReactiveList<T> sortedBy(Function<? super T, ? extends F> field) {
        return shown(items.stream().sorted(Comparator.comparing(field)).toList());
    }

    @Override
    public ReactiveList<T> reversed() {
        return shown(items.reversed());
    }

    @Override
    public int size() {
        return items.size();
    }

    @Override
    public int count(Predicate<? super T> predicate) {
        return (int) items.stream().filter(predicate).count();
    }

    @Override
    public void reload() {
        items = new ArrayList<>(loader.get());
    }

    private ReactiveList<T> shown(List<T> shown) {
        return new LoadedResource<>(() -> shown, key);
    }
}
