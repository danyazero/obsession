package ua.danyazero.obsession.spring;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

final class DoubleSerializer extends ValueSerializer<Double> {

    @Override
    public void serialize(Double value, JsonGenerator out, SerializationContext ctx) throws JacksonException {
        if (Double.isFinite(value)) {
            out.writeNumber(value.doubleValue());
        } else {
            NonFinite.write(value, out);
        }
    }
}
