package ua.danyazero.obsession.api.action;


import ua.danyazero.obsession.api.Event;
import ua.danyazero.obsession.api.dom.HTMLElement;

@FunctionalInterface
public interface BiServerEventHandler<E extends HTMLElement, A, B> extends ServerSide {
    void accept(Event<E> event, A first, B second);
}
