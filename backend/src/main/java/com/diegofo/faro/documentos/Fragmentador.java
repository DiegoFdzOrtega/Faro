package com.diegofo.faro.documentos;

import java.util.ArrayList;
import java.util.List;

/**
 * Parte los documentos en fragmentos de tamaño parecido sin cortar párrafos por la mitad,
 * con un poco de solape para no perder contexto, y recuerda en qué sección y página está cada uno.
 * Es código puro (sin IA ni Spring) para poder probarlo con tests unitarios.
 */
public class Fragmentador {

    private final int tamanoObjetivo;
    private final int solape;

    public Fragmentador(int tamanoObjetivo, int solape) {
        this.tamanoObjetivo = tamanoObjetivo;
        this.solape = solape;
    }

    public Fragmentador() {
        this(900, 150);
    }

    public List<Fragmento> fragmentar(List<Pagina> paginas) {
        List<Fragmento> resultado = new ArrayList<>();
        String seccion = null;
        for (Pagina pagina : paginas) {
            StringBuilder actual = new StringBuilder();
            // Texto con el que arranca un fragmento (el solape del anterior): si no se le añade nada, se descarta
            String semilla = "";
            for (String parrafo : pagina.texto().split("\\R\\s*\\R")) {
                String limpio = parrafo.strip();
                if (limpio.isEmpty()) {
                    continue;
                }
                if (limpio.startsWith("#")) {
                    // Un título nuevo cierra el fragmento anterior: así cada fragmento es de una sola sección
                    cerrar(resultado, actual, semilla, seccion, pagina.numero());
                    actual.setLength(0);
                    semilla = "";
                    seccion = limpio.replaceFirst("^#+\\s*", "").strip();
                    continue;
                }
                for (String trozo : partirSiEsEnorme(limpio)) {
                    if (actual.length() > semilla.length() && actual.length() + trozo.length() > tamanoObjetivo) {
                        cerrar(resultado, actual, semilla, seccion, pagina.numero());
                        semilla = cola(actual.toString());
                        actual.setLength(0);
                        actual.append(semilla);
                    }
                    if (actual.length() > 0) {
                        actual.append(actual.length() == semilla.length() ? " " : "\n\n");
                    }
                    actual.append(trozo);
                }
            }
            cerrar(resultado, actual, semilla, seccion, pagina.numero());
        }
        return resultado;
    }

    private void cerrar(List<Fragmento> resultado, StringBuilder texto, String semilla, String seccion, Integer pagina) {
        String t = texto.toString().strip();
        if (t.length() >= 40 && !t.equals(semilla.strip())) {
            resultado.add(new Fragmento(t, seccion, pagina));
        }
    }

    /** Las últimas frases del fragmento anterior, para empezar el siguiente con contexto. */
    private String cola(String texto) {
        if (texto.length() <= solape) {
            return "";
        }
        String final_ = texto.substring(texto.length() - solape);
        int inicioFrase = final_.indexOf(". ");
        return inicioFrase >= 0 ? final_.substring(inicioFrase + 2) : "";
    }

    /** Un párrafo gigante (típico de PDF) se parte por frases. */
    private List<String> partirSiEsEnorme(String parrafo) {
        if (parrafo.length() <= tamanoObjetivo) {
            return List.of(parrafo);
        }
        List<String> trozos = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (String frase : parrafo.split("(?<=[.!?])\\s+")) {
            if (actual.length() > 0 && actual.length() + frase.length() > tamanoObjetivo) {
                trozos.add(actual.toString());
                actual.setLength(0);
            }
            if (actual.length() > 0) {
                actual.append(' ');
            }
            actual.append(frase);
        }
        if (actual.length() > 0) {
            trozos.add(actual.toString());
        }
        return trozos;
    }
}
