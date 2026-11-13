package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.blueprint.RefFacet;

import java.util.function.Function;

public interface Ref<T> {

    @RefReads(RefFacet.VALUE)
    T get();

    <V> void set(Function<T, V> field, V value);

    Edit<T> edit();

    void update(T value);

    void remove();

    @RefReads(RefFacet.PENDING)
    boolean isPending();

    @RefReads(RefFacet.ERROR)
    String error();

    @RefReads(RefFacet.INDEX)
    int index();

    @RefReads(RefFacet.FIRST)
    boolean isFirst();

    @RefReads(RefFacet.LAST)
    boolean isLast();
}
