package com.diegofo.faro.web;

import com.diegofo.faro.rag.Fuente;
import com.diegofo.faro.rag.RagService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PreguntaController {

    private final RagService rag;
    private final ObjectMapper json;

    public PreguntaController(RagService rag, ObjectMapper json) {
        this.rag = rag;
        this.json = json;
    }

    /** Respuesta en directo (Server-Sent Events): [reformulada] → fuentes → texto palabra a palabra → fin. */
    @PostMapping(value = "/preguntar", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> preguntar(@Valid @RequestBody PreguntaRequest peticion) {
        return rag.responderEnDirecto(peticion.pregunta(), peticion.historialOVacio())
                .map(e -> Sse.evento(json, e.tipo(), e.datos()));
    }

    /** Solo la búsqueda, sin IA: útil para ver qué fragmentos encuentra una pregunta. */
    @PostMapping("/buscar")
    public List<Fuente> buscar(@Valid @RequestBody PreguntaRequest peticion) {
        return rag.buscar(peticion.pregunta());
    }
}
