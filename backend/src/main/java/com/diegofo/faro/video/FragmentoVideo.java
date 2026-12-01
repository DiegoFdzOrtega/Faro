package com.diegofo.faro.video;

/** Trozo de la transcripción que se indexa por separado, con su tramo de tiempo para citarlo. */
public record FragmentoVideo(String texto, double inicio, double fin) {
}
