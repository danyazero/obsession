package ua.danyazero.obsession.runtime;

import java.nio.charset.StandardCharsets;

public final class Html {

    private Html() { }

    public static byte[] bytes(String markup) {
        return markup.getBytes(StandardCharsets.UTF_8);
    }
}
