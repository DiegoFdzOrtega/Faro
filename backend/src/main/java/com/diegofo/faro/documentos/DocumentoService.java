package com.diegofo.faro.documentos;

import com.diegofo.faro.config.FaroProperties;
import com.diegofo.faro.video.FragmentadorVideo;
import com.diegofo.faro.video.FragmentoVideo;
import com.diegofo.faro.video.Segmento;
import com.diegofo.faro.video.Tiempo;
import com.diegofo.faro.video.TranscripcionException;
import com.diegofo.faro.video.TranscriptorWhisper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Indexado: documento → páginas → fragmentos → embeddings (Ollama) → índice vectorial.
 * Cada fragmento lleva en sus metadatos el documento, la sección y la página (o el minuto, en vídeos),
 * para poder citarlo.
 * <p>
 * Los vídeos y audios se guardan al momento y se transcriben en segundo plano, de uno en uno,
 * porque Whisper tarda (más o menos lo que dura el vídeo con un modelo pequeño en CPU).
 */
@Service
public class DocumentoService {

    public static final String META_DOCUMENTO_ID = "documentoId";
    public static final String META_DOCUMENTO = "documento";
    public static final String META_SECCION = "seccion";
    public static final String META_PAGINA = "pagina";
    public static final String META_INICIO = "inicio";
    public static final String META_FIN = "fin";

    private static final Logger log = LoggerFactory.getLogger(DocumentoService.class);

    private final LectorDocumentos lector;
    private final Fragmentador fragmentador = new Fragmentador();
    private final FragmentadorVideo fragmentadorVideo = new FragmentadorVideo();
    private final TranscriptorWhisper transcriptor;
    private final SimpleVectorStore indice;
    private final Catalogo catalogo;
    private final Path originales;
    private final Path transcripciones;
    private final File ficheroIndice;
    private final Clock clock;
    private final ObjectMapper json = new ObjectMapper();

    /** Un solo hilo: las transcripciones van en cola para no ahogar el ordenador. */
    private final ExecutorService cola = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "faro-transcripcion");
        t.setDaemon(true);
        return t;
    });
    private final Map<String, Future<?>> tareas = new ConcurrentHashMap<>();
    private final Map<String, Process> procesos = new ConcurrentHashMap<>();

    public DocumentoService(LectorDocumentos lector, TranscriptorWhisper transcriptor, SimpleVectorStore indice,
                            Catalogo catalogo, FaroProperties props, Clock clock) throws IOException {
        this.lector = lector;
        this.transcriptor = transcriptor;
        this.indice = indice;
        this.catalogo = catalogo;
        this.clock = clock;
        this.originales = Files.createDirectories(props.datos().resolve("originales"));
        this.transcripciones = Files.createDirectories(props.datos().resolve("transcripciones"));
        this.ficheroIndice = props.datos().resolve("vectores.json").toFile();
    }

    public List<DocumentoInfo> listar() {
        return catalogo.todos();
    }

    /** PDF, Markdown o TXT: se lee e indexa en el momento. */
    public synchronized DocumentoInfo subir(String nombre, byte[] contenido, boolean demo) {
        String limpio = limpiar(nombre);
        String tipo = LectorDocumentos.tipo(limpio);
        if (LectorDocumentos.esMultimedia(limpio)) {
            throw new IllegalStateException("Los vídeos y audios se suben con subirMultimedia");
        }
        comprobarNombreLibre(limpio);

        long inicio = System.currentTimeMillis();
        List<Pagina> paginas = lector.leer(limpio, contenido);
        List<Fragmento> fragmentos = fragmentador.fragmentar(paginas);
        if (fragmentos.isEmpty()) {
            throw new IllegalStateException("«" + limpio + "» no tiene texto que se pueda leer (¿es un PDF escaneado?)");
        }

        String id = UUID.randomUUID().toString();
        List<Document> paraIndexar = new ArrayList<>();
        for (Fragmento f : fragmentos) {
            Map<String, Object> meta = metaBase(id, limpio);
            if (f.seccion() != null) meta.put(META_SECCION, f.seccion());
            if (f.pagina() != null) meta.put(META_PAGINA, f.pagina());
            // El título de la sección ayuda a encontrar el fragmento aunque el texto no lo repita
            String texto = f.seccion() == null ? f.texto() : f.seccion() + "\n\n" + f.texto();
            paraIndexar.add(new Document(UUID.randomUUID().toString(), texto, meta));
        }
        indexar(paraIndexar);

        try {
            Files.write(rutaOriginal(id, limpio), contenido);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        Integer numPaginas = "pdf".equals(tipo) ? paginas.size() : null;
        DocumentoInfo info = new DocumentoInfo(id, limpio, tipo, contenido.length, numPaginas, fragmentos.size(),
                clock.instant(), demo, paraIndexar.stream().map(Document::getId).toList(),
                DocumentoInfo.LISTO, null, null, null);
        catalogo.anadir(info);
        log.info("Indexado «{}»: {} fragmentos en {} ms", limpio, fragmentos.size(), System.currentTimeMillis() - inicio);
        return info;
    }

    /**
     * Vídeo o audio: se guarda y se devuelve enseguida con estado «transcribiendo».
     * La transcripción e indexado siguen en segundo plano; la web va consultando el progreso.
     */
    public DocumentoInfo subirMultimedia(String nombre, InputStream contenido) {
        String limpio = limpiar(nombre);
        String tipo = LectorDocumentos.tipo(limpio);
        if (!LectorDocumentos.esMultimedia(limpio)) {
            throw new IllegalStateException("«" + limpio + "» no es un vídeo ni un audio");
        }
        DocumentoInfo info;
        synchronized (this) {
            comprobarNombreLibre(limpio);
            String id = UUID.randomUUID().toString();
            long bytes;
            try {
                Path destino = rutaOriginal(id, limpio);
                bytes = Files.copy(contenido, destino, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new UncheckedIOException("No se pudo guardar «" + limpio + "»", e);
            }
            info = new DocumentoInfo(id, limpio, tipo, bytes, null, 0, clock.instant(), false, List.of(),
                    DocumentoInfo.TRANSCRIBIENDO, 0.0, null, null);
            catalogo.anadir(info);
        }
        encolar(info.id());
        return info;
    }

    /** Si Faro se cerró a mitad de una transcripción, al arrancar se vuelve a poner en cola. */
    public void reanudarPendientes() {
        for (DocumentoInfo d : catalogo.todos()) {
            if (DocumentoInfo.TRANSCRIBIENDO.equals(d.estado())) {
                log.info("Retomando la transcripción de «{}»", d.nombre());
                catalogo.actualizar(d.conProgreso(0));
                encolar(d.id());
            }
        }
    }

    /** Vuelve a intentarlo después de un error (por ejemplo, tras instalar faster-whisper). */
    public DocumentoInfo reintentar(String id) {
        DocumentoInfo info = buscar(id);
        if (!DocumentoInfo.ERROR.equals(info.estado())) {
            throw new IllegalStateException("«" + info.nombre() + "» no tiene ningún error que reintentar");
        }
        DocumentoInfo enCola = info.conProgreso(0);
        catalogo.actualizar(enCola);
        encolar(id);
        return enCola;
    }

    private void encolar(String id) {
        tareas.put(id, cola.submit(() -> transcribirEIndexar(id)));
    }

    private void transcribirEIndexar(String id) {
        Optional<DocumentoInfo> pendiente = catalogo.porId(id);
        if (pendiente.isEmpty()) return; // lo han borrado mientras esperaba
        DocumentoInfo info = pendiente.get();
        long inicio = System.currentTimeMillis();
        try {
            final double[] ultimo = {0};
            List<Segmento> segmentos = transcriptor.transcribir(rutaOriginal(id, info.nombre()),
                    p -> {
                        // Se guarda cada 2 % para no escribir el catálogo con cada frase
                        if (p - ultimo[0] >= 0.02) {
                            ultimo[0] = p;
                            catalogo.porId(id).ifPresent(d -> catalogo.actualizar(d.conProgreso(p)));
                        }
                    },
                    proceso -> procesos.put(id, proceso));
            if (catalogo.porId(id).isEmpty()) return;

            List<FragmentoVideo> fragmentos = fragmentadorVideo.fragmentar(segmentos);
            if (fragmentos.isEmpty()) {
                throw new TranscripcionException("No se ha entendido ninguna frase. ¿Tiene voz el archivo?");
            }
            json.writeValue(rutaTranscripcion(id).toFile(), segmentos);

            List<Document> paraIndexar = new ArrayList<>();
            for (FragmentoVideo f : fragmentos) {
                Map<String, Object> meta = metaBase(id, info.nombre());
                meta.put(META_INICIO, f.inicio());
                meta.put(META_FIN, f.fin());
                paraIndexar.add(new Document(UUID.randomUUID().toString(), f.texto(), meta));
            }
            synchronized (this) {
                if (catalogo.porId(id).isEmpty()) return;
                indexar(paraIndexar);
                double duracion = segmentos.get(segmentos.size() - 1).fin();
                catalogo.actualizar(info.lista(fragmentos.size(), paraIndexar.stream().map(Document::getId).toList(), duracion));
            }
            log.info("Indexado «{}»: {} frases, {} fragmentos en {} s", info.nombre(), segmentos.size(), fragmentos.size(),
                    (System.currentTimeMillis() - inicio) / 1000);
        } catch (Exception e) {
            log.warn("No se pudo transcribir «{}»: {}", info.nombre(), e.getMessage());
            String mensaje = e instanceof TranscripcionException ? e.getMessage()
                    : "No se pudo indexar: " + e.getMessage() + " ¿Está Ollama abierto?";
            catalogo.porId(id).ifPresent(d -> catalogo.actualizar(d.conError(mensaje)));
        } finally {
            procesos.remove(id);
            tareas.remove(id);
        }
    }

    /** El archivo tal y como se subió, para abrirlo en el navegador (el PDF en la página citada, el vídeo en el minuto). */
    public Original original(String id) {
        DocumentoInfo info = buscar(id);
        Path ruta = rutaOriginal(id, info.nombre());
        if (!Files.exists(ruta)) {
            throw new NoSuchElementException("No se encuentra el archivo original de «" + info.nombre() + "»");
        }
        return new Original(info, ruta);
    }

    public record Original(DocumentoInfo info, Path ruta) {
    }

    /** Las frases transcritas de un vídeo o audio, con su segundo de inicio y fin. */
    public List<Segmento> segmentos(String id) {
        DocumentoInfo info = buscar(id);
        Path ruta = rutaTranscripcion(id);
        if (!Files.exists(ruta)) {
            throw new NoSuchElementException("«" + info.nombre() + "» todavía no tiene transcripción");
        }
        try {
            return json.readValue(ruta.toFile(), new TypeReference<List<Segmento>>() {});
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Transcripción completa con marcas de tiempo, en texto: "[12:30] Hola equipo…". */
    public String transcripcion(String id) {
        StringBuilder sb = new StringBuilder(buscar(id).nombre()).append("\n\n");
        for (Segmento s : segmentos(id)) {
            sb.append('[').append(Tiempo.formato(s.inicio())).append("] ").append(s.texto()).append('\n');
        }
        return sb.toString();
    }

    public synchronized void eliminar(String id) {
        DocumentoInfo info = buscar(id);
        // Si se estaba transcribiendo, se para
        Optional.ofNullable(procesos.remove(id)).ifPresent(Process::destroyForcibly);
        Optional.ofNullable(tareas.remove(id)).ifPresent(t -> t.cancel(true));
        if (!info.fragmentoIds().isEmpty()) {
            indice.delete(info.fragmentoIds());
            indice.save(ficheroIndice);
        }
        catalogo.quitar(id);
        try {
            Files.deleteIfExists(rutaOriginal(id, info.nombre()));
            Files.deleteIfExists(rutaTranscripcion(id));
            Files.deleteIfExists(originales.resolveSibling("resumenes").resolve(id + ".json"));
        } catch (IOException e) {
            log.warn("No se pudo borrar el original de {}", info.nombre(), e);
        }
    }

    @PreDestroy
    void cerrar() {
        procesos.values().forEach(Process::destroyForcibly);
        cola.shutdownNow();
    }

    private synchronized void indexar(List<Document> documentos) {
        indice.add(documentos);
        indice.save(ficheroIndice);
    }

    private DocumentoInfo buscar(String id) {
        return catalogo.porId(id).orElseThrow(() -> new NoSuchElementException("No existe el documento " + id));
    }

    private void comprobarNombreLibre(String nombre) {
        if (catalogo.existeNombre(nombre)) {
            throw new IllegalStateException("Ya hay un documento llamado «" + nombre + "». Bórralo antes de subirlo de nuevo.");
        }
    }

    private static Map<String, Object> metaBase(String id, String nombre) {
        Map<String, Object> meta = new HashMap<>();
        meta.put(META_DOCUMENTO_ID, id);
        meta.put(META_DOCUMENTO, nombre);
        return meta;
    }

    private static String limpiar(String nombre) {
        return Path.of(nombre).getFileName().toString().strip();
    }

    private Path rutaOriginal(String id, String nombre) {
        return originales.resolve(id + "-" + nombre);
    }

    private Path rutaTranscripcion(String id) {
        return transcripciones.resolve(id + ".json");
    }
}
