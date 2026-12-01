package com.diegofo.faro.video;

import java.util.ArrayList;
import java.util.List;

/**
 * Agrupa las frases de la transcripción en trozos de unos 900 caracteres, sin cortar ninguna frase.
 * Cada trozo repite la última frase del anterior para que una idea partida en dos no se pierda,
 * y empieza un trozo nuevo si hay un silencio largo (suele ser un cambio de tema).
 */
public class FragmentadorVideo {

    private final int tamano;
    private final double silencioDeCorte;

    public FragmentadorVideo() {
        this(900, 8.0);
    }

    public FragmentadorVideo(int tamano, double silencioDeCorte) {
        this.tamano = tamano;
        this.silencioDeCorte = silencioDeCorte;
    }

    public List<FragmentoVideo> fragmentar(List<Segmento> segmentos) {
        List<FragmentoVideo> resultado = new ArrayList<>();
        List<Segmento> actual = new ArrayList<>();
        int longitud = 0;
        Segmento anterior = null;

        for (Segmento s : segmentos) {
            String texto = s.texto() == null ? "" : s.texto().strip();
            if (texto.isEmpty()) continue;
            Segmento limpio = new Segmento(s.inicio(), s.fin(), texto);

            boolean lleno = longitud > 0 && longitud + 1 + texto.length() > tamano;
            boolean silencio = anterior != null && limpio.inicio() - anterior.fin() >= silencioDeCorte;
            if (!actual.isEmpty() && (lleno || silencio)) {
                resultado.add(unir(actual));
                Segmento semilla = actual.get(actual.size() - 1);
                actual = new ArrayList<>();
                longitud = 0;
                // Solapamiento: la última frase pasa al trozo siguiente (salvo tras un silencio largo)
                if (!silencio && semilla.texto().length() + 1 + texto.length() <= tamano) {
                    actual.add(semilla);
                    longitud = semilla.texto().length();
                }
            }
            actual.add(limpio);
            longitud += (longitud > 0 ? 1 : 0) + texto.length();
            anterior = limpio;
        }
        if (!actual.isEmpty()) {
            resultado.add(unir(actual));
        }
        return resultado;
    }

    private static FragmentoVideo unir(List<Segmento> segmentos) {
        StringBuilder sb = new StringBuilder();
        for (Segmento s : segmentos) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(s.texto());
        }
        return new FragmentoVideo(sb.toString(), segmentos.get(0).inicio(), segmentos.get(segmentos.size() - 1).fin());
    }
}
