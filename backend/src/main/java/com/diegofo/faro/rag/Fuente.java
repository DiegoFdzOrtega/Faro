package com.diegofo.faro.rag;

/** Fragmento que la IA tiene delante al responder. n es el número con el que lo cita: [n]. */
public record Fuente(int n, String documentoId, String documento, String seccion, Integer pagina, String texto,
                     double similitud) {
}
