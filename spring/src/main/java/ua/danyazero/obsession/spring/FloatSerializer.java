package ua.danyazero.obsession.spring;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

final class FloatSerializer extends ValueSerializer<Float> {

    @Override
    public void serialize(Float value, JsonGenerator out, SerializationContext ctx) throws JacksonException {
        if (Float.isFinite(value)) {
            out.writeNumber(value.doubleValue());
        } else {
            NonFinite.write(value, out);
        }
    }
}
