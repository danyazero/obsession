package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.view.ReactiveView;

import static ua.danyazero.obsession.api.elements.ReactiveElements.span;

@Page(path = "/items/{id}", title = "Item")
public class Item implements ReactiveComponent {

    long id;
    String sort;

    public Item(long id, String sort) {
        this.id = id;
        this.sort = sort;
    }

    @Override
    public ReactiveView render() {
        return span(Text.of("Item " + id + " by " + sort));
    }
}
