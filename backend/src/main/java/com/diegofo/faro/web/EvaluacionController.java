package com.diegofo.faro.web;

import com.diegofo.faro.evaluacion.CasoPrueba;
import com.diegofo.faro.evaluacion.EvaluacionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

@RestController
@RequestMapping("/api/evaluacion")
public class EvaluacionController {

    private final EvaluacionService evaluacion;
    private final ObjectMapper json;

    public EvaluacionController(EvaluacionService evaluacion, ObjectMapper json) {
        this.evaluacion = evaluacion;
        this.json = json;
    }

    @GetMapping("/preguntas")
    public List<CasoPrueba> preguntas() {
        return evaluacion.casos();
    }

    /** Lanza el examen completo; cada resultado llega en cuanto termina. */
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> ejecutar() {
        return evaluacion.ejecutar().map(e -> Sse.evento(json, String.valueOf(e.get("tipo")), e.get("datos")));
    }
}
