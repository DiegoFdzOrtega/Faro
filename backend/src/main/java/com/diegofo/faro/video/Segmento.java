package com.diegofo.faro.video;

/** Frase transcrita, con el segundo en que empieza y en el que acaba. */
public record Segmento(double inicio, double fin, String texto) {
}
