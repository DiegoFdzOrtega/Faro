package com.diegofo.faro.web;

import com.diegofo.faro.documentos.DocumentoInfo;
import com.diegofo.faro.documentos.DocumentoService;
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
import java.nio.charset.StandardCharsets;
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

    @PostMapping(consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoVista subir(@RequestParam("archivo") MultipartFile archivo) throws IOException {
        String nombre = archivo.getOriginalFilename() == null ? "documento.txt" : archivo.getOriginalFilename();
        return DocumentoVista.de(documentos.subir(nombre, archivo.getBytes(), false));
    }

    /** Abre el documento original en el navegador. Para un PDF, añade #page=N a la URL para ir a esa página. */
    @GetMapping("/{id}/original")
    public ResponseEntity<Resource> original(@PathVariable String id) {
        DocumentoService.Original o = documentos.original(id);
        MediaType tipo = "pdf".equals(o.info().tipo())
                ? MediaType.APPLICATION_PDF
                : new MediaType("text", "plain", StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(tipo)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(o.info().nombre(), StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(o.ruta()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String id) {
        documentos.eliminar(id);
    }

    /** La ficha sin la lista interna de ids de fragmentos. */
    public record DocumentoVista(String id, String nombre, String tipo, long bytes, Integer paginas, int fragmentos,
                                 java.time.Instant subidoEn, boolean demo) {
        static DocumentoVista de(DocumentoInfo d) {
            return new DocumentoVista(d.id(), d.nombre(), d.tipo(), d.bytes(), d.paginas(), d.fragmentos(), d.subidoEn(), d.demo());
        }
    }
}
