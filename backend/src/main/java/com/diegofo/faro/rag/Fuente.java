package com.diegofo.faro.rag;

/**
 * Fragmento que la IA tiene delante al responder. n es el número con el que lo cita: [n].
 * En documentos lleva sección y página; en vídeos y audios, el tramo en segundos (inicio y fin).
 */
public record Fuente(int n, String documentoId, String documento, String seccion, Integer pagina,
                     Double inicio, Double fin, String texto, double similitud) {
}
