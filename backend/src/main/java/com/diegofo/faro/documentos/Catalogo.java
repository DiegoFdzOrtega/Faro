package com.diegofo.faro.documentos;

import com.diegofo.faro.config.FaroProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Lista de documentos subidos, guardada en datos/catalogo.json. */
@Component
public class Catalogo {

    private final Path fichero;
    private final ObjectMapper json = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT);
    private final List<DocumentoInfo> documentos = new ArrayList<>();

    public Catalogo(FaroProperties props) throws IOException {
        Files.createDirectories(props.datos());
        this.fichero = props.datos().resolve("catalogo.json");
        if (Files.exists(fichero)) {
            documentos.addAll(json.readValue(fichero.toFile(), new TypeReference<List<DocumentoInfo>>() {}));
        }
    }

    public synchronized List<DocumentoInfo> todos() {
        return documentos.stream().sorted(Comparator.comparing(DocumentoInfo::subidoEn).reversed()).toList();
    }

    public synchronized Optional<DocumentoInfo> porId(String id) {
        return documentos.stream().filter(d -> d.id().equals(id)).findFirst();
    }

    public synchronized boolean existeNombre(String nombre) {
        return documentos.stream().anyMatch(d -> d.nombre().equalsIgnoreCase(nombre));
    }

    public synchronized void anadir(DocumentoInfo info) {
        documentos.add(info);
        guardar();
    }

    /** Sustituye la ficha (por ejemplo, para guardar el progreso de una transcripción). */
    public synchronized void actualizar(DocumentoInfo info) {
        documentos.replaceAll(d -> d.id().equals(info.id()) ? info : d);
        guardar();
    }

    public synchronized void quitar(String id) {
        documentos.removeIf(d -> d.id().equals(id));
        guardar();
    }

    private void guardar() {
        try {
            json.writeValue(fichero.toFile(), documentos);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar el catálogo", e);
        }
    }
}
