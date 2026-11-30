package com.diegofo.faro.documentos;

/** Texto de una página. En Markdown y TXT no hay páginas: numero es null. */
public record Pagina(Integer numero, String texto) {
}
