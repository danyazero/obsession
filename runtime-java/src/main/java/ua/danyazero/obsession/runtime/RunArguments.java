package ua.danyazero.obsession.runtime;

import java.lang.reflect.Type;
import java.util.Map;

final class RunArguments implements Arguments {

    private final Arguments args;
    private final Map<String, Object> written;
    private InvalidRequestException failure;

    RunArguments(Arguments args, Map<String, Object> written) {
        this.args = args;
        this.written = written;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String key, Type type) {
        if (written.containsKey(key)) {
            return (T) written.get(key);
        }

        try {
            return args.get(key, type);
        } catch (InvalidRequestException e) {
            failure = e;
            throw e;
        }
    }

    InvalidRequestException failure() {
        return failure;
    }
}
