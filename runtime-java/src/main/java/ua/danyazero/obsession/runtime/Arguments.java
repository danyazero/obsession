package ua.danyazero.obsession.runtime;

import java.lang.reflect.Type;

public interface Arguments {

    <T> T get(String key, Type type);
}
