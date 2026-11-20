package ua.danyazero.obsession.runtime;

@FunctionalInterface
public interface StateCodec {

    String encode(Object value);
}
