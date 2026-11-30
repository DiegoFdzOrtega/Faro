package com.diegofo.faro.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.codec.ServerSentEvent;

/** Convierte cualquier objeto en un evento SSE con el dato en JSON (así no se pierden espacios ni saltos de línea). */
final class Sse {

    private Sse() {
    }

    static ServerSentEvent<String> evento(ObjectMapper json, String tipo, Object datos) {
        try {
            return ServerSentEvent.<String>builder().event(tipo).data(json.writeValueAsString(datos)).build();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
