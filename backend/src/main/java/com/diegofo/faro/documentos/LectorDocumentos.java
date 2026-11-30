package com.diegofo.faro.documentos;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Saca el texto de PDF (página a página), Markdown y TXT. */
@Component
public class LectorDocumentos {

    public static String tipo(String nombre) {
        String n = nombre.toLowerCase(Locale.ROOT);
        if (n.endsWith(".pdf")) return "pdf";
        if (n.endsWith(".md") || n.endsWith(".markdown")) return "md";
        if (n.endsWith(".txt")) return "txt";
        throw new FormatoNoSoportadoException("Formato no soportado: sube un PDF, Markdown (.md) o texto (.txt)");
    }

    public List<Pagina> leer(String nombre, byte[] contenido) {
        return switch (tipo(nombre)) {
            case "pdf" -> leerPdf(nombre, contenido);
            default -> List.of(new Pagina(null, new String(contenido, StandardCharsets.UTF_8)));
        };
    }

    private List<Pagina> leerPdf(String nombre, byte[] contenido) {
        ByteArrayResource recurso = new ByteArrayResource(contenido) {
            @Override
            public String getFilename() {
                return nombre;
            }
        };
        List<Document> paginas = new PagePdfDocumentReader(recurso).get();
        return paginas.stream()
                .map(d -> new Pagina(numeroDePagina(d), d.getText() == null ? "" : d.getText()))
                .filter(p -> !p.texto().isBlank())
                .toList();
    }

    private static Integer numeroDePagina(Document d) {
        Object n = d.getMetadata().get("page_number");
        return n instanceof Number num ? num.intValue() : null;
    }
}
