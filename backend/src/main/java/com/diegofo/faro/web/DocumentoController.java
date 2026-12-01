package com.diegofo.faro.web;

import com.diegofo.faro.documentos.DocumentoInfo;
import com.diegofo.faro.documentos.DocumentoService;
import com.diegofo.faro.documentos.LectorDocumentos;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/documentos")
public class DocumentoController {

    private final DocumentoService documentos;

    public DocumentoController(DocumentoService documentos) {
        this.documentos = documentos;
    }

    @GetMapping
    public List<DocumentoVista> listar() {
        return documentos.listar().stream().map(DocumentoVista::de).toList();
    }

    /** Documentos: se indexan al momento. Vídeos y audios: se devuelven «transcribiendo» y siguen en segundo plano. */
    @PostMapping(consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoVista subir(@RequestParam("archivo") MultipartFile archivo) throws IOException {
        String nombre = archivo.getOriginalFilename() == null ? "documento.txt" : archivo.getOriginalFilename();
        if (LectorDocumentos.esMultimedia(nombre)) {
            try (InputStream in = archivo.getInputStream()) {
                return DocumentoVista.de(documentos.subirMultimedia(nombre, in));
            }
        }
        return DocumentoVista.de(documentos.subir(nombre, archivo.getBytes(), false));
    }

    /**
     * Abre el original en el navegador. Para un PDF, añade #page=N a la URL para ir a esa página;
     * para un vídeo, #t=SEGUNDOS. Spring atiende las peticiones por rangos (Range), que es lo que
     * usa el navegador para saltar a un minuto sin descargar el vídeo entero.
     */
    @GetMapping("/{id}/original")
    public ResponseEntity<Resource> original(@PathVariable String id) {
        DocumentoService.Original o = documentos.original(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(LectorDocumentos.mime(o.info().nombre())))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(o.info().nombre(), StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(o.ruta()));
    }

    /** Transcripción completa de un vídeo o audio, con la marca de tiempo de cada frase. */
    @GetMapping(value = "/{id}/transcripcion", produces = "text/plain;charset=UTF-8")
    public String transcripcion(@PathVariable String id) {
        return documentos.transcripcion(id);
    }

    @PostMapping("/{id}/reintentar")
    public DocumentoVista reintentar(@PathVariable String id) {
        return DocumentoVista.de(documentos.reintentar(id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String id) {
        documentos.eliminar(id);
    }

    /** La ficha sin la lista interna de ids de fragmentos. */
    public record DocumentoVista(String id, String nombre, String tipo, long bytes, Integer paginas, int fragmentos,
                                 Instant subidoEn, boolean demo, String estado, Double progreso, String error,
                                 Double duracion) {
        static DocumentoVista de(DocumentoInfo d) {
            return new DocumentoVista(d.id(), d.nombre(), d.tipo(), d.bytes(), d.paginas(), d.fragmentos(), d.subidoEn(),
                    d.demo(), d.estado(), d.progreso(), d.error(), d.duracion());
        }
    }
}
