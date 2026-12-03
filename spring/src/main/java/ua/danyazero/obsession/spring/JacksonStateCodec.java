package ua.danyazero.obsession.spring;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import ua.danyazero.obsession.runtime.StateCodec;

import java.time.Instant;

final class JacksonStateCodec implements StateCodec {

    private final JsonMapper mapper = JsonMapper.builder()
            .addModule(new SimpleModule().addSerializer(Instant.class, new InstantSerializer()))
            .build();

    @Override
    public String encode(Object value) {
        return mapper.writeValueAsString(value);
    }
}
