package ua.danyazero.obsession.blueprint;

import java.util.Objects;

public record PageConfig(
        String title,
        String lang,
        String head
) {

    public PageConfig {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(lang, "lang");
    }

    public boolean hasHead() {
        return head != null;
    }
}
