package ua.danyazero.obsession.blueprint;

import java.util.Objects;

public record PageConfig(
        String title,
        String lang
) {

    public PageConfig {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(lang, "lang");
    }
}
