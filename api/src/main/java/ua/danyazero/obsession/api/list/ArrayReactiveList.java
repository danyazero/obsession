package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.Element;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

final class ArrayReactiveList<T> extends ArrayList<T> implements ReactiveList<T> {

    public ArrayReactiveList(Collection<? extends T> items) {
        super(nonNull(items));
    }

    @Override
    public boolean add(T value) {
        return super.add(nonNull(value));
    }

    @Override
    public void add(int index, T value) {
        super.add(index, nonNull(value));
    }

    @Override
    public T set(int index, T value) {
        return super.set(index, nonNull(value));
    }

    @Override
    public boolean addAll(Collection<? extends T> items) {
        return super.addAll(nonNull(items));
    }

    @Override
    public boolean addAll(int index, Collection<? extends T> items) {
        return super.addAll(index, nonNull(items));
    }

    @Override
    public void replaceAll(UnaryOperator<T> operator) {
        super.replaceAll(it -> nonNull(operator.apply(it)));
    }

    @Override
    public ReactiveList<T> where(Predicate<? super T> predicate) {
        return new ArrayReactiveList<>(stream().filter(predicate).toList());
    }

    @Override
    public <K extends Comparable<? super K>> ReactiveList<T> sortedBy(Function<? super T, ? extends K> field) {
        return new ArrayReactiveList<>(stream().sorted(Sorting.byField(field)).toList());
    }

    @Override
    public ReactiveList<T> reversed() {
        var reversed = new ArrayReactiveList<T>(this);
        Collections.reverse(reversed);

        return reversed;
    }

    @Override
    public int count(Predicate<? super T> predicate) {
        return (int) stream().filter(predicate).count();
    }

    @Override
    public ReactiveEach<T> each(Function<? super T, ?> key, Function<? super Ref<T>, ? extends Element> factory) {
        throw new UnsupportedOperationException("each(...) is compiled into the page, so it can be invoked only in render()");
    }

    @Override
    public ReactiveEach<T> each(Function<? super Ref<T>, ? extends Element> factory) {
        throw new UnsupportedOperationException("each(...) is compiled into the page, so it can be invoked only in render()");
    }

    private static <C extends Collection<?>> C nonNull(C items) {
        for (var item : items) nonNull(item);

        return items;
    }

    private static <T> T nonNull(T item) {
        return Objects.requireNonNull(item, "A ReactiveList cannot hold null");
    }
}
