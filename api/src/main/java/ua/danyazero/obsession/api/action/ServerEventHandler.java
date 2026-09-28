package ua.danyazero.obsession.api.action;


import ua.danyazero.obsession.api.Event;
import ua.danyazero.obsession.api.dom.HTMLElement;

@FunctionalInterface
public interface ServerEventHandler<E extends HTMLElement, A> extends Handler {
    void accept(Event<E> event, A first);
}
