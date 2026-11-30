package com.diegofo.faro.rag;

import java.text.Normalizer;
import java.util.Locale;

/** Minúsculas y sin tildes, para comparar textos sin que importe cómo los escriba la IA. */
public final class Normalizar {

    private Normalizar() {
    }

    public static String texto(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
