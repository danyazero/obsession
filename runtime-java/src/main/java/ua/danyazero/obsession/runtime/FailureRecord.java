package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.action.ErrorDetails;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

final class FailureRecord {

    private static final System.Logger LOGGER = System.getLogger(RenderContext.class.getName());

    private FailureRecord() { }

    static byte[] json(String id, Throwable exception, StateCodec codec) throws IOException {
        var record = new LinkedHashMap<String, Object>();
        record.put("id", id);
        record.put("types", types(exception));

        if (exception instanceof ErrorDetails<?> source) {
            try {
                var withDetails = new LinkedHashMap<>(record);
                withDetails.put("details", source.details());
                return encode(withDetails, codec);
            } catch (IOException | RuntimeException e) {
                LOGGER.log(System.Logger.Level.WARNING, "The failure record of incident " + id + " has no details, because they cannot be written", e);
            }
        }

        return encode(record, codec);
    }

    private static byte[] encode(Object value, StateCodec codec) throws IOException {
        var bytes = new ByteArrayOutputStream();
        codec.write(value, bytes);

        return bytes.toByteArray();
    }

    static List<String> types(Throwable exception) {
        var types = new ArrayList<String>();
        for (Class<?> type = exception.getClass(); type != Object.class; type = type.getSuperclass()) {
            types.add(type.getName());
        }

        return List.copyOf(types);
    }
}
