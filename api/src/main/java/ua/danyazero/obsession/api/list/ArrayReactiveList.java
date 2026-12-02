package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.Element;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

final class ArrayReactiveList<T> extends ArrayList<T> implements ReactiveList<T> {
    public ArrayReactiveList(Collection<? extends T> items) {
        super(items);
    }

    @Override
    public ReactiveList<T> where(Predicate<? super T> predicate) {
        return new ArrayReactiveList<>(stream().filter(predicate).toList());
    }

    @Override
    public <K extends Comparable<? super K>> ReactiveList<T> sortedBy(Function<? super T, ? extends K> field) {
        return new ArrayReactiveList<>(stream().sorted(Comparator.comparing(field)).toList());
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
}
