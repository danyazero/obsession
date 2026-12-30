package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.view.ReactiveView;

import static ua.danyazero.obsession.api.elements.ReactiveElements.*;

@Page(path = "/draft", title = "Draft")
public class Draft implements ReactiveComponent {

    @State boolean valid;
    @State String text = "";

    @Override
    public ReactiveView render() {
        return div(
                input(it -> it.onKeyUp(e -> {
                    text = e.target.value;
                    valid = Validators.valid(text);
                })),
                button(it -> it.disabled(!Validators.ready(text)), Text.of("Save")),
                p(Text.of("Valid: " + valid)));
    }
}
