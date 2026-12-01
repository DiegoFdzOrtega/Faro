package com.diegofo.faro.documentos;

import java.time.Instant;
import java.util.List;

/**
 * Ficha de un documento, vídeo o audio subido. fragmentoIds sirve para borrarlo del índice.
 *
 * @param estado   listo, transcribiendo o error (los documentos de texto están listos al momento)
 * @param progreso de 0 a 1 mientras se transcribe
 * @param duracion segundos, solo en vídeos y audios
 */
public record DocumentoInfo(String id, String nombre, String tipo, long bytes, Integer paginas, int fragmentos,
                            Instant subidoEn, boolean demo, List<String> fragmentoIds,
                            String estado, Double progreso, String error, Double duracion) {

    public static final String LISTO = "listo";
    public static final String TRANSCRIBIENDO = "transcribiendo";
    public static final String ERROR = "error";

    public DocumentoInfo {
        if (estado == null) estado = LISTO; // catálogos guardados antes de que existieran los vídeos
        if (fragmentoIds == null) fragmentoIds = List.of();
    }

    public boolean esMultimedia() {
        return LectorDocumentos.esMultimedia(nombre);
    }

    public DocumentoInfo conProgreso(double p) {
        return new DocumentoInfo(id, nombre, tipo, bytes, paginas, fragmentos, subidoEn, demo, fragmentoIds, TRANSCRIBIENDO, p, null, duracion);
    }

    public DocumentoInfo conError(String mensaje) {
        return new DocumentoInfo(id, nombre, tipo, bytes, paginas, fragmentos, subidoEn, demo, fragmentoIds, ERROR, null, mensaje, duracion);
    }

    public DocumentoInfo lista(int numFragmentos, List<String> ids, Double segundos) {
        return new DocumentoInfo(id, nombre, tipo, bytes, paginas, numFragmentos, subidoEn, demo, ids, LISTO, null, null, segundos);
    }
}
