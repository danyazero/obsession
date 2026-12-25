package ua.danyazero.obsession.runtime;

public final class Callbacks {

    private Callbacks() { }

    public static void none(Object... arguments) { }

    public static <T> T unavailable(Object... arguments) {
        throw new UnsupportedOperationException("A callback that returns a value runs only in the browser");
    }
}
