package com.diegofo.faro.evaluacion;

import com.diegofo.faro.rag.RagService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pasa el examen de preguntas de prueba y va enviando cada resultado según termina. */
@Service
public class EvaluacionService {

    private final RagService rag;
    private final List<CasoPrueba> casos;

    public EvaluacionService(RagService rag, ObjectMapper json) throws IOException {
        this.rag = rag;
        try (InputStream in = new ClassPathResource("evaluacion/preguntas.json").getInputStream()) {
            this.casos = json.readValue(in, new TypeReference<List<CasoPrueba>>() {});
        }
    }

    public List<CasoPrueba> casos() {
        return casos;
    }

    /** Eventos: un "caso" por pregunta y un "resumen" al final. */
    public Flux<Map<String, Object>> ejecutar() {
        List<ResultadoCaso> hechos = new ArrayList<>();
        Flux<Map<String, Object>> porCaso = Flux.range(0, casos.size())
                .concatMap(i -> Mono.fromCallable(() -> Evaluador.puntuar(i + 1, casos.get(i), rag.responder(casos.get(i).pregunta())))
                        .subscribeOn(Schedulers.boundedElastic()))
                .doOnNext(hechos::add)
                .map(r -> Map.<String, Object>of("tipo", "caso", "datos", r));
        Mono<Map<String, Object>> resumen = Mono.fromSupplier(() -> Map.<String, Object>of("tipo", "resumen", "datos", Evaluador.resumir(hechos)));
        return Flux.concat(porCaso, resumen);
    }
}
