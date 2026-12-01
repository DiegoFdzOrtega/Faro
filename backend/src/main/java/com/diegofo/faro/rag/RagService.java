package com.diegofo.faro.rag;

import com.diegofo.faro.config.FaroProperties;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.diegofo.faro.documentos.DocumentoService.*;

/**
 * RAG: 1) busca los fragmentos más parecidos a la pregunta, 2) se los da a la IA numerados,
 * 3) la IA responde citándolos. Si no hay ningún fragmento relevante, ni siquiera se pregunta
 * a la IA: así no puede inventarse una respuesta.
 */
@Service
public class RagService {

    private final SimpleVectorStore indice;
    private final ChatClient chat;
    private final FaroProperties props;
    private final ResumenService resumenes;

    public RagService(SimpleVectorStore indice, ChatClient.Builder chat, FaroProperties props, ResumenService resumenes) {
        this.indice = indice;
        this.chat = chat.defaultSystem(Instrucciones.SISTEMA).build();
        this.props = props;
        this.resumenes = resumenes;
    }

    public List<Fuente> buscar(String pregunta) {
        List<Document> encontrados = indice.similaritySearch(SearchRequest.builder()
                .query(pregunta)
                .topK(props.fragmentosPorPregunta())
                .similarityThreshold(props.similitudMinima())
                .build());
        List<Fuente> fuentes = new ArrayList<>();
        for (Document d : encontrados) {
            Map<String, Object> m = d.getMetadata();
            fuentes.add(new Fuente(fuentes.size() + 1,
                    String.valueOf(m.get(META_DOCUMENTO_ID)),
                    String.valueOf(m.get(META_DOCUMENTO)),
                    m.get(META_SECCION) == null ? null : String.valueOf(m.get(META_SECCION)),
                    m.get(META_PAGINA) instanceof Number n ? n.intValue() : null,
                    m.get(META_INICIO) instanceof Number i ? i.doubleValue() : null,
                    m.get(META_FIN) instanceof Number f ? f.doubleValue() : null,
                    d.getText(),
                    d.getScore() == null ? 0 : d.getScore()));
        }
        return fuentes;
    }

    /** Respuesta completa de una vez (la usa la evaluación). */
    public Respuesta responder(String pregunta) {
        long inicio = System.currentTimeMillis();
        List<Fuente> fuentes = buscar(pregunta);
        if (fuentes.isEmpty()) {
            return new Respuesta(Instrucciones.NO_ENCONTRADO, fuentes, Set.of(), true, System.currentTimeMillis() - inicio);
        }
        String texto = chat.prompt().user(Instrucciones.mensaje(pregunta, fuentes)).call().content();
        texto = texto == null ? "" : texto.strip();
        return new Respuesta(texto, fuentes, Instrucciones.citas(texto, fuentes.size()), Instrucciones.esRechazo(texto),
                System.currentTimeMillis() - inicio);
    }

    /**
     * Pregunta de seguimiento: primero se reescribe con la conversación anterior para que se entienda sola
     * ("¿y si me caso?" → "¿Cuántos días de permiso me corresponden si me caso?") y con esa se busca y se responde.
     */
    public Flux<EventoRespuesta> responderEnDirecto(String pregunta, List<TurnoAnterior> historial) {
        // "Hazme un resumen del vídeo": no basta con 5 trozos, hay que leerlo entero
        Optional<Resumenes.Grabacion> aResumir = resumenes.grabacionPara(pregunta);
        if (aResumir.isPresent()) {
            return resumenes.resumir(pregunta, aResumir.get());
        }
        return Mono.fromCallable(() -> reformular(pregunta, historial))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(buscada -> Flux.concat(
                        buscada.equals(pregunta.strip()) ? Flux.<EventoRespuesta>empty() : Flux.just(EventoRespuesta.reformulada(buscada)),
                        responderEnDirecto(buscada)))
                .onErrorResume(e -> Flux.just(EventoRespuesta.error(
                        "No he podido hablar con la IA. Comprueba que Ollama está abierto. (" + e.getMessage() + ")")));
    }

    String reformular(String pregunta, List<TurnoAnterior> historial) {
        // Las respuestas «No lo encuentro» no aportan contexto y confunden al reescribir
        List<TurnoAnterior> utiles = historial.stream()
                .filter(t -> t.respuesta() != null && !t.respuesta().isBlank() && !Instrucciones.esRechazo(t.respuesta()))
                .toList();
        if (utiles.isEmpty()) {
            return pregunta.strip();
        }
        List<TurnoAnterior> ultimos = utiles.subList(Math.max(0, utiles.size() - 3), utiles.size());
        String texto = chat.prompt()
                .system(Instrucciones.SISTEMA_REFORMULAR)
                .user(Instrucciones.mensajeReformular(ultimos, pregunta))
                .call()
                .content();
        return Instrucciones.limpiarReformulada(texto, pregunta.strip());
    }

    /** Respuesta en directo, palabra a palabra, como en ChatGPT. */
    public Flux<EventoRespuesta> responderEnDirecto(String pregunta) {
        return Flux.defer(() -> {
            long inicio = System.currentTimeMillis();
            List<Fuente> fuentes = buscar(pregunta);
            if (fuentes.isEmpty()) {
                return Flux.just(
                        EventoRespuesta.fuentes(fuentes),
                        EventoRespuesta.texto(Instrucciones.NO_ENCONTRADO),
                        EventoRespuesta.fin(resumen(Set.of(), true, inicio)));
            }
            StringBuilder completo = new StringBuilder();
            Flux<EventoRespuesta> texto = chat.prompt()
                    .user(Instrucciones.mensaje(pregunta, fuentes))
                    .stream()
                    .content()
                    .doOnNext(completo::append)
                    .map(EventoRespuesta::texto);
            Mono<EventoRespuesta> fin = Mono.fromSupplier(() -> EventoRespuesta.fin(resumen(
                    Instrucciones.citas(completo.toString(), fuentes.size()),
                    Instrucciones.esRechazo(completo.toString()), inicio)));
            return Flux.concat(Mono.just(EventoRespuesta.fuentes(fuentes)), texto, fin);
        }).onErrorResume(e -> Flux.just(EventoRespuesta.error(
                "No he podido hablar con la IA. Comprueba que Ollama está abierto. (" + e.getMessage() + ")")));
    }

    private static Map<String, Object> resumen(Set<Integer> citadas, boolean rechazada, long inicio) {
        return Map.<String, Object>of("citadas", citadas, "rechazada", rechazada, "ms", System.currentTimeMillis() - inicio);
    }
}
