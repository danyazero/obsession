package ua.danyazero.obsession.spring.actions;

import ua.danyazero.obsession.api.action.ErrorDetails;

public class TitleTaken extends RuntimeException implements ErrorDetails<String> {

    private final String title;

    public TitleTaken(String title) {
        super("The title is taken");
        this.title = title;
    }

    @Override
    public String details() {
        return title;
    }
}
