package ua.danyazero.obsession.blueprint;

public sealed interface ListKey {

    ListKey ITEM = new Item();

    record Field(String name) implements ListKey { }

    record Item() implements ListKey { }
}
