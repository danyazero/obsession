package ua.danyazero.obsession.spring;

import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.JacksonIOException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import ua.danyazero.obsession.api.list.ReactiveList;
import ua.danyazero.obsession.runtime.ActionRequest;
import ua.danyazero.obsession.runtime.Arguments;
import ua.danyazero.obsession.runtime.InvalidRequestException;
import ua.danyazero.obsession.runtime.StateCodec;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.time.Instant;
import java.util.ArrayList;

final class JacksonStateCodec implements StateCodec {

    private final JsonMapper mapper = JsonMapper.builder()
            .addModule(new SimpleModule()
                    .addSerializer(Instant.class, new InstantSerializer())
                    .addSerializer(double.class, new DoubleSerializer())
                    .addSerializer(Double.class, new DoubleSerializer())
                    .addSerializer(float.class, new FloatSerializer())
                    .addSerializer(Float.class, new FloatSerializer())
                    .addSerializer(new ReactiveListSerializer())
                    .addDeserializer(ReactiveList.class, new ReactiveListDeserializer()))
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .build();

    @Override
    public void write(Object value, OutputStream out) {
        mapper.writeValue(out, value);
    }

    @Override
    public ActionRequest read(InputStream in) throws IOException {
        var body = readJsonTree(in);
        var runs = new ArrayList<ActionRequest.Run>();
        var items = body == null ? null : body.get("runs");
        if (items == null || !items.isArray()) {
            throw new InvalidRequestException("The request has no list of runs");
        }
        for (var run : items) {
            var action = run.get("action");
            var args = run.get("args");
            runs.add(new ActionRequest.Run(
                    action != null && action.isString() ? action.stringValue() : null,
                    args != null && args.isObject() ? new JacksonArguments(args) : null
            ));
        }

        return new ActionRequest(runs);
    }

    private JsonNode readJsonTree(InputStream in) throws IOException {
        try {
            return mapper.readTree(in);
        } catch (JacksonIOException e) {
            throw e.getCause();
        } catch (JacksonException e) {
            throw new InvalidRequestException("The request is not JSON", e);
        }
    }

    private final class JacksonArguments implements Arguments {
        private final JsonNode args;

        JacksonArguments(JsonNode args) {
            this.args = args;
        }

        @Override
        public <T> T get(String key, Type type) {
            var value = args.get(key);
            if (value == null) {
                throw new InvalidRequestException("The request has no argument " + key);
            }

            try {
                return mapper.treeToValue(value, mapper.constructType(type));
            } catch (JacksonException e) {
                throw new InvalidRequestException("The argument " + key + " is not a " + type.getTypeName(), e);
            }
        }
    }
}
