package ua.danyazero.obsession.blueprint.codec;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdSerializer;
import ua.danyazero.obsession.blueprint.Position;

public class IgnorePositions extends StdSerializer<Position> {

    IgnorePositions() {
        super(Position.class);
    }

    @Override
    public void serialize(Position value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
        gen.writeNull();
    }
}
