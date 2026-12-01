package com.diegofo.faro.rag;

import com.diegofo.faro.config.FaroProperties;
import com.diegofo.faro.documentos.DocumentoInfo;
import com.diegofo.faro.documentos.DocumentoService;
import com.diegofo.faro.video.FragmentadorVideo;
import com.diegofo.faro.video.FragmentoVideo;
import com.diegofo.faro.video.Segmento;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Resume un vídeo o audio entero: notas de cada parte (con progreso en directo) y, al final,
 * el resumen citando la parte de cada punto. Las notas se guardan en disco, así que pedir
 * el resumen otra vez es casi instantáneo.
 */
@Service
public class ResumenService {

    private static final Logger log = LoggerFactory.getLogger(ResumenService.class);

    private final ChatClient chat;
    private final DocumentoService documentos;
    private final Path carpeta;
    private final ObjectMapper json = new ObjectMapper();

    public ResumenService(ChatClient.Builder chat, DocumentoService documentos, FaroProperties props) throws IOException {
        this.chat = chat.build();
        this.documentos = documentos;
        this.carpeta = Files.createDirectories(props.datos().resolve("resumenes"));
    }

    /** Si la pregunta pide un resumen y hay vídeos o audios listos, cuál hay que resumir. */
    public Optional<Resumenes.Grabacion> grabacionPara(String pregunta) {
        if (!Resumenes.pideResumen(pregunta)) return Optional.empty();
        List<Resumenes.Grabacion> grabaciones = documentos.listar().stream()
                .filter(d -> DocumentoInfo.LISTO.equals(d.estado()) && d.esMultimedia())
                .map(d -> new Resumenes.Grabacion(d.id(), d.nombre(), d.subidoEn().toEpochMilli()))
                .toList();
        return Resumenes.elegir(pregunta, grabaciones);
    }

    /** Eventos: varios "progreso" (parte a parte) → "fuentes" (las partes) → "texto"… → "fin". */
    public Flux<EventoRespuesta> resumir(String pregunta, Resumenes.Grabacion g) {
        return Flux.<EventoRespuesta>create(salida -> {
            long inicio = System.currentTimeMillis();
            try {
                List<Segmento> segmentos = documentos.segmentos(g.id());
                int caracteres = segmentos.stream().mapToInt(s -> s.texto().length() + 1).sum();
                List<FragmentoVideo> partes = new FragmentadorVideo(Resumenes.tamanoParte(caracteres), Double.MAX_VALUE)
                        .fragmentar(segmentos);

                List<String> notas = notasGuardadas(g.id(), partes.size());
                for (int i = notas.size(); i < partes.size(); i++) {
                    if (salida.isCancelled()) return; // han cerrado la pestaña o pulsado «Detener»
                    salida.next(EventoRespuesta.progreso(Map.of("hecho", i, "total", partes.size(), "documento", g.nombre())));
                    FragmentoVideo p = partes.get(i);
                    String nota = chat.prompt()
                            .system(Resumenes.SISTEMA_NOTAS)
                            .user(Resumenes.mensajeNotas(i + 1, partes.size(), p.inicio(), p.fin(), p.texto()))
                            .call()
                            .content();
                    notas.add(nota == null ? "" : nota.strip());
                    guardarNotas(g.id(), partes.size(), notas);
                }

                List<Fuente> fuentes = new ArrayList<>();
                List<double[]> tramos = new ArrayList<>();
                for (int i = 0; i < partes.size(); i++) {
                    FragmentoVideo p = partes.get(i);
                    tramos.add(new double[]{p.inicio(), p.fin()});
                    // similitud 0: no viene de una búsqueda, la web no enseña el «parecido»
                    fuentes.add(new Fuente(i + 1, g.id(), g.nombre(), "Parte " + (i + 1) + " de " + partes.size(), null,
                            p.inicio(), p.fin(), notas.get(i), 0));
                }
                salida.next(EventoRespuesta.fuentes(fuentes));

                StringBuilder completo = new StringBuilder();
                chat.prompt()
                        .system(Resumenes.SISTEMA_RESUMEN)
                        .user(Resumenes.mensajeResumen(g.nombre(), notas, tramos, pregunta))
                        .stream()
                        .content()
                        .doOnNext(t -> {
                            completo.append(t);
                            salida.next(EventoRespuesta.texto(t));
                        })
                        .blockLast();
                salida.next(EventoRespuesta.fin(Map.of(
                        "citadas", Instrucciones.citas(completo.toString(), fuentes.size()),
                        "rechazada", false,
                        "ms", System.currentTimeMillis() - inicio)));
                salida.complete();
            } catch (Exception e) {
                log.warn("No se pudo resumir «{}»: {}", g.nombre(), e.getMessage());
                salida.next(EventoRespuesta.error("No he podido resumir «" + g.nombre() + "». ¿Está Ollama abierto? (" + e.getMessage() + ")"));
                salida.complete();
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /** Notas guardadas de un resumen anterior (si el vídeo se partió igual). */
    private List<String> notasGuardadas(String id, int partes) {
        File f = carpeta.resolve(id + ".json").toFile();
        try {
            if (f.exists()) {
                NotasGuardadas g = json.readValue(f, NotasGuardadas.class);
                if (g.partes() == partes && g.notas() != null && g.notas().size() <= partes) {
                    return new ArrayList<>(g.notas());
                }
            }
        } catch (IOException e) {
            log.warn("Notas de resumen ilegibles para {}, se rehacen", id);
        }
        return new ArrayList<>();
    }

    private void guardarNotas(String id, int partes, List<String> notas) {
        try {
            json.writeValue(carpeta.resolve(id + ".json").toFile(), new NotasGuardadas(partes, notas));
        } catch (IOException e) {
            log.warn("No se pudieron guardar las notas de {}", id, e);
        }
    }

    record NotasGuardadas(int partes, List<String> notas) {
    }
}
