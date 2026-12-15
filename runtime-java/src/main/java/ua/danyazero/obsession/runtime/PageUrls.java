package ua.danyazero.obsession.runtime;

import java.util.Objects;

public record PageUrls(String assets, String actions) {

    public PageUrls {
        Objects.requireNonNull(assets, "assets");
        Objects.requireNonNull(actions, "actions");
    }
}
