package com.diegofo.faro.documentos;

import java.time.Instant;
import java.util.List;

/** Ficha de un documento subido. fragmentoIds sirve para borrarlo del índice. */
public record DocumentoInfo(String id, String nombre, String tipo, long bytes, Integer paginas, int fragmentos,
                            Instant subidoEn, boolean demo, List<String> fragmentoIds) {
}
