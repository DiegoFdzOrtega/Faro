package com.diegofo.faro.documentos;

/** Trozo de documento que se indexa por separado; guarda de dónde sale para poder citarlo. */
public record Fragmento(String texto, String seccion, Integer pagina) {
}
