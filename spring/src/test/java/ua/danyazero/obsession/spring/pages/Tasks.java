package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.list.ReactiveList;
import ua.danyazero.obsession.api.view.ReactiveView;

import static ua.danyazero.obsession.api.elements.ReactiveElements.span;

@Page(path = "/tasks", title = "Tasks")
public class Tasks implements ReactiveComponent {

    @State
    ReactiveList<String> tasks;

    @Override
    public ReactiveView render() {
        return span(Text.of(tasks == null ? "No list" : "A list"));
    }
}
