package com.diegofo.faro.documentos;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Saca el texto de PDF (página a página), Markdown y TXT. Los vídeos y audios se transcriben aparte. */
@Component
public class LectorDocumentos {

    private static final Set<String> VIDEO = Set.of("mp4", "webm", "mov", "mkv", "m4v");
    private static final Set<String> AUDIO = Set.of("mp3", "m4a", "wav", "ogg", "opus", "flac", "aac");

    public static String tipo(String nombre) {
        String n = nombre.toLowerCase(Locale.ROOT);
        String ext = n.contains(".") ? n.substring(n.lastIndexOf('.') + 1) : "";
        if (ext.equals("pdf")) return "pdf";
        if (ext.equals("md") || ext.equals("markdown")) return "md";
        if (ext.equals("txt")) return "txt";
        if (VIDEO.contains(ext)) return "video";
        if (AUDIO.contains(ext)) return "audio";
        throw new FormatoNoSoportadoException("Formato no soportado: sube un PDF, Markdown, TXT, un vídeo (MP4, WebM, MOV, MKV) o un audio (MP3, M4A, WAV…)");
    }

    public static boolean esMultimedia(String nombre) {
        String t = tipo(nombre);
        return t.equals("video") || t.equals("audio");
    }

    /** Tipo MIME para que el navegador reproduzca el archivo. */
    public static String mime(String nombre) {
        String n = nombre.toLowerCase(Locale.ROOT);
        String ext = n.substring(n.lastIndexOf('.') + 1);
        return switch (ext) {
            case "mp4", "m4v" -> "video/mp4";
            case "webm" -> "video/webm";
            case "mov" -> "video/quicktime";
            case "mkv" -> "video/x-matroska";
            case "mp3" -> "audio/mpeg";
            case "m4a", "aac" -> "audio/mp4";
            case "wav" -> "audio/wav";
            case "ogg", "opus" -> "audio/ogg";
            case "flac" -> "audio/flac";
            case "pdf" -> "application/pdf";
            default -> "text/plain;charset=UTF-8";
        };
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
