package ua.danyazero.obsession.spring;

import tools.jackson.databind.json.JsonMapper;
import ua.danyazero.obsession.runtime.StateCodec;

final class JacksonStateCodec implements StateCodec {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Override
    public String encode(Object value) {
        return mapper.writeValueAsString(value);
    }
}
