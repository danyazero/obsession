package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.Load;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.view.ReactiveView;

import java.io.FileNotFoundException;

import static ua.danyazero.obsession.api.elements.ReactiveElements.span;

public class TaskCount implements ReactiveComponent {

    @State int total;

    @Load
    void load() throws FileNotFoundException {
        throw new FileNotFoundException("tasks.json");
    }

    @Override
    public ReactiveView render() {
        return span(Text.of(total));
    }
}
