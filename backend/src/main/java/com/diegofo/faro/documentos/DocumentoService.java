package com.diegofo.faro.documentos;

import com.diegofo.faro.config.FaroProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.*;

/**
 * Indexado: documento → páginas → fragmentos → embeddings (Ollama) → índice vectorial.
 * Cada fragmento lleva en sus metadatos el documento, la sección y la página, para poder citarlo.
 */
@Service
public class DocumentoService {

    public static final String META_DOCUMENTO_ID = "documentoId";
    public static final String META_DOCUMENTO = "documento";
    public static final String META_SECCION = "seccion";
    public static final String META_PAGINA = "pagina";

    private static final Logger log = LoggerFactory.getLogger(DocumentoService.class);

    private final LectorDocumentos lector;
    private final Fragmentador fragmentador = new Fragmentador();
    private final SimpleVectorStore indice;
    private final Catalogo catalogo;
    private final Path originales;
    private final File ficheroIndice;
    private final Clock clock;

    public DocumentoService(LectorDocumentos lector, SimpleVectorStore indice, Catalogo catalogo,
                            FaroProperties props, Clock clock) throws IOException {
        this.lector = lector;
        this.indice = indice;
        this.catalogo = catalogo;
        this.clock = clock;
        this.originales = Files.createDirectories(props.datos().resolve("originales"));
        this.ficheroIndice = props.datos().resolve("vectores.json").toFile();
    }

    public List<DocumentoInfo> listar() {
        return catalogo.todos();
    }

    public synchronized DocumentoInfo subir(String nombre, byte[] contenido, boolean demo) {
        String limpio = Path.of(nombre).getFileName().toString().strip();
        String tipo = LectorDocumentos.tipo(limpio);
        if (catalogo.existeNombre(limpio)) {
            throw new IllegalStateException("Ya hay un documento llamado «" + limpio + "». Bórralo antes de subirlo de nuevo.");
        }

        long inicio = System.currentTimeMillis();
        List<Pagina> paginas = lector.leer(limpio, contenido);
        List<Fragmento> fragmentos = fragmentador.fragmentar(paginas);
        if (fragmentos.isEmpty()) {
            throw new IllegalStateException("«" + limpio + "» no tiene texto que se pueda leer (¿es un PDF escaneado?)");
        }

        String id = UUID.randomUUID().toString();
        List<Document> paraIndexar = new ArrayList<>();
        for (Fragmento f : fragmentos) {
            Map<String, Object> meta = new HashMap<>();
            meta.put(META_DOCUMENTO_ID, id);
            meta.put(META_DOCUMENTO, limpio);
            if (f.seccion() != null) meta.put(META_SECCION, f.seccion());
            if (f.pagina() != null) meta.put(META_PAGINA, f.pagina());
            // El título de la sección ayuda a encontrar el fragmento aunque el texto no lo repita
            String texto = f.seccion() == null ? f.texto() : f.seccion() + "\n\n" + f.texto();
            paraIndexar.add(new Document(UUID.randomUUID().toString(), texto, meta));
        }
        indice.add(paraIndexar);
        indice.save(ficheroIndice);

        try {
            Files.write(originales.resolve(id + "-" + limpio), contenido);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        Integer numPaginas = "pdf".equals(tipo) ? paginas.size() : null;
        DocumentoInfo info = new DocumentoInfo(id, limpio, tipo, contenido.length, numPaginas, fragmentos.size(),
                clock.instant(), demo, paraIndexar.stream().map(Document::getId).toList());
        catalogo.anadir(info);
        log.info("Indexado «{}»: {} fragmentos en {} ms", limpio, fragmentos.size(), System.currentTimeMillis() - inicio);
        return info;
    }

    /** El archivo tal y como se subió, para abrirlo en el navegador (el PDF, en la página citada). */
    public Original original(String id) {
        DocumentoInfo info = catalogo.porId(id)
                .orElseThrow(() -> new NoSuchElementException("No existe el documento " + id));
        Path ruta = originales.resolve(id + "-" + info.nombre());
        if (!Files.exists(ruta)) {
            throw new NoSuchElementException("No se encuentra el archivo original de «" + info.nombre() + "»");
        }
        return new Original(info, ruta);
    }

    public record Original(DocumentoInfo info, Path ruta) {
    }

    public synchronized void eliminar(String id) {
        DocumentoInfo info = catalogo.porId(id)
                .orElseThrow(() -> new NoSuchElementException("No existe el documento " + id));
        indice.delete(info.fragmentoIds());
        indice.save(ficheroIndice);
        catalogo.quitar(id);
        try {
            Files.deleteIfExists(originales.resolve(id + "-" + info.nombre()));
        } catch (IOException e) {
            log.warn("No se pudo borrar el original de {}", info.nombre(), e);
        }
    }
}
