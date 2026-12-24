package ua.danyazero.obsession.spring;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;

final class NonFinite {

    private static final String TAG = "$double";

    private NonFinite() { }

    static void write(Number value, JsonGenerator out) throws JacksonException {
        out.writeStartObject();
        out.writeStringProperty(TAG, value.toString());
        out.writeEndObject();
    }
}
