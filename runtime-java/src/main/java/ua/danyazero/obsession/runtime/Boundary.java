package ua.danyazero.obsession.runtime;

public sealed interface Boundary {

    static Boundary id(int value) {
        return new Id(value);
    }

    static Boundary key(String escaped) {
        return new Key(escaped);
    }

    record Id(int value) implements Boundary {
        public Id {
            if (value < 0) throw new IllegalArgumentException("A boundary id cannot be negative, but it is " + value);
        }
    }

    record Key(String escaped) implements Boundary { }
}
