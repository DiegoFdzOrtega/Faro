package com.diegofo.faro.rag;

import com.diegofo.faro.video.Tiempo;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Resúmenes de vídeos y audios enteros. Una búsqueda normal solo ve los 5 trozos más parecidos
 * a la pregunta; para resumir hay que leerlo todo. Se hace en dos pasos (map-reduce):
 * notas breves de cada parte y, al final, un resumen a partir de esas notas, citando la parte de cada punto.
 * <p>
 * Código puro: se prueba sin Ollama.
 */
public final class Resumenes {

    /** "resúmeme", "hazme un resumen", "¿de qué trata?", "¿qué se ha hecho en la clase?", "puntos clave"… */
    private static final Pattern PIDE_RESUMEN = Pattern.compile(
            "\\b(resum\\w*|sintetiza\\w*|de que (va|trata)\\w*|que se (dice|explica|cuenta|ha (hecho|visto|explicado|dado))"
                    + "|que (ha|han|hemos|habeis) (hecho|visto|explicado|dado|dicho)|puntos (clave|principales|importantes)"
                    + "|ideas (clave|principales))\\b");

    /** Palabras que no sirven para reconocer de qué vídeo se habla. */
    private static final Set<String> VACIAS = Set.of("video", "audio", "clase", "resumen", "resumeme", "hazme", "sobre",
            "este", "esta", "todo", "para", "como", "donde", "cuando", "dicho", "hecho", "explicado");

    public static final String SISTEMA_NOTAS = """
            Tomas notas de una parte de una grabación (una clase, una reunión o una formación).
            Escribe de 2 a 4 viñetas muy breves, en español, con lo que se explica o se hace en esta parte.
            Usa solo lo que aparece en el texto. Sin introducción ni conclusión: solo las viñetas, empezando por "- ".
            """;

    public static final String SISTEMA_RESUMEN = """
            Escribes el resumen de una grabación a partir de las notas de cada una de sus partes, numeradas [1], [2]…
            Reglas:
            1. Empieza con una frase que diga de qué trata la grabación.
            2. Después, una lista de 4 a 8 puntos en el orden en que pasan.
            3. Termina cada punto con el número de la parte de donde sale, por ejemplo [3]. Puede ser más de uno: [3][4].
            4. No inventes nada que no esté en las notas. Responde en español.
            """;

    private Resumenes() {
    }

    public static boolean pideResumen(String pregunta) {
        return PIDE_RESUMEN.matcher(Normalizar.texto(pregunta)).find();
    }

    /** Un vídeo o audio que se puede resumir. */
    public record Grabacion(String id, String nombre, long subidoEnMs) {
    }

    /**
     * De qué grabación habla la pregunta: la que nombra (por palabras de su título) o, si no nombra ninguna,
     * la más reciente ("resúmeme el vídeo" suele referirse al último que se ha subido).
     */
    public static Optional<Grabacion> elegir(String pregunta, List<Grabacion> grabaciones) {
        if (grabaciones.isEmpty()) return Optional.empty();
        Set<String> palabrasPregunta = palabras(pregunta);
        Grabacion mejor = null;
        int mejorCoincidencias = 0;
        for (Grabacion g : grabaciones) {
            // Se busca cada palabra dentro del título: así "multimedia" encuentra "TAMEDAM2Multimedia-9-11"
            String titulo = Normalizar.texto(g.nombre().replaceFirst("\\.[^.]+$", ""));
            int coincidencias = (int) palabrasPregunta.stream().filter(titulo::contains).count();
            if (coincidencias > mejorCoincidencias) {
                mejor = g;
                mejorCoincidencias = coincidencias;
            }
        }
        if (mejor != null) return Optional.of(mejor);
        return grabaciones.stream().max(Comparator.comparingLong(Grabacion::subidoEnMs));
    }

    private static Set<String> palabras(String texto) {
        Set<String> r = new HashSet<>();
        for (String p : Normalizar.texto(texto).split("[^a-z0-9]+")) {
            if (p.length() >= 4 && !VACIAS.contains(p)) r.add(p);
        }
        return r;
    }

    /**
     * Tamaño de cada parte: unos 4.000 caracteres (4-5 minutos de clase), pero nunca más de 24 partes,
     * para que las notas de todas quepan juntas en lo que el modelo puede leer de una vez.
     */
    public static int tamanoParte(int caracteresTotales) {
        return Math.max(4000, (int) Math.ceil(caracteresTotales / 24.0));
    }

    public static String mensajeNotas(int parte, int total, double inicio, double fin, String texto) {
        return "Parte " + parte + " de " + total + " (minuto " + Tiempo.formato(inicio) + "–" + Tiempo.formato(fin) + "):\n\n" + texto.strip();
    }

    /** Las notas de cada parte, numeradas, y la petición tal como la escribió la persona. */
    public static String mensajeResumen(String nombre, List<String> notas, List<double[]> tramos, String pregunta) {
        StringBuilder sb = new StringBuilder("Grabación: ").append(nombre).append("\n\nNotas por partes:\n\n");
        for (int i = 0; i < notas.size(); i++) {
            double[] t = tramos.get(i);
            sb.append('[').append(i + 1).append("] (minuto ").append(Tiempo.formato(t[0])).append('–').append(Tiempo.formato(t[1])).append(")\n")
                    .append(notas.get(i).strip()).append("\n\n");
        }
        sb.append("Petición: ").append(pregunta.strip());
        return sb.toString();
    }
}
