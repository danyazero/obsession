package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.blueprint.RefActionKind;
import ua.danyazero.obsession.blueprint.RefFacet;

import java.util.function.Function;

public interface Ref<T> {

    @RefReads(RefFacet.VALUE)
    T get();

    @RefActions(RefActionKind.PATCH)
    <V> void set(Function<T, V> field, V value);

    @EditStep(EditStep.Kind.START)
    Edit<T> edit();

    @RefActions(RefActionKind.REPLACE)
    void update(T value);

    @RefActions(RefActionKind.REMOVE)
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
