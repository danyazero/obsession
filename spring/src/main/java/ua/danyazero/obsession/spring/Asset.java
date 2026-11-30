package ua.danyazero.obsession.spring;

import org.springframework.http.MediaType;

public record Asset(
        MediaType type,
        byte[] data
) { }
