package com.diegofo.faro.rag;

import com.diegofo.faro.video.Tiempo;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cómo se le habla a la IA y cómo se lee lo que devuelve.
 * Código puro: se prueba con tests unitarios sin necesidad de Ollama.
 */
public final class Instrucciones {

    public static final String NO_ENCONTRADO = "No lo encuentro en los documentos.";

    public static final String SISTEMA = """
            Eres Faro, el asistente interno de una empresa. Respondes preguntas del equipo usando \
            SOLO la información de los fragmentos numerados que se te dan. Algunos fragmentos son \
            transcripciones de vídeos: úsalos igual que el resto.

            Reglas:
            1. Si los fragmentos no contienen la respuesta, contesta exactamente: "%s" y nada más.
            2. Después de cada dato, pon entre corchetes el número del fragmento de donde sale, por ejemplo [2].
            3. No inventes cifras, plazos, nombres ni normas que no aparezcan en los fragmentos.
            4. Responde en español, de forma clara y breve: como mucho 5 frases o una lista corta.
            """.formatted(NO_ENCONTRADO);

    public static final String SISTEMA_REFORMULAR = """
            Reescribes preguntas de seguimiento para que se entiendan solas, sin la conversación.
            Devuelve SOLO la pregunta reescrita, en español, en una línea, sin comillas ni explicaciones.
            Si la pregunta ya se entiende sola, devuélvela igual.
            """;

    private static final Pattern CITA = Pattern.compile("\\[(\\d{1,2})]");

    private Instrucciones() {
    }

    /** El mensaje de usuario: los fragmentos numerados y, al final, la pregunta. */
    public static String mensaje(String pregunta, List<Fuente> fuentes) {
        StringBuilder sb = new StringBuilder("Fragmentos:\n\n");
        for (Fuente f : fuentes) {
            sb.append('[').append(f.n()).append("] ").append(f.documento());
            if (f.seccion() != null) sb.append(" > ").append(f.seccion());
            if (f.pagina() != null) sb.append(" (página ").append(f.pagina()).append(')');
            if (f.inicio() != null) sb.append(" (vídeo, minuto ").append(Tiempo.formato(f.inicio())).append(')');
            sb.append('\n').append(f.texto()).append("\n\n");
        }
        sb.append("Pregunta: ").append(pregunta.strip());
        return sb.toString();
    }

    /** Mensaje para convertir "¿y si es festivo?" en una pregunta completa usando la conversación anterior. */
    public static String mensajeReformular(List<TurnoAnterior> historial, String pregunta) {
        StringBuilder sb = new StringBuilder("Conversación:\n");
        for (TurnoAnterior t : historial) {
            sb.append("Usuario: ").append(t.pregunta().strip()).append('\n');
            String r = t.respuesta() == null ? "" : t.respuesta().replaceAll("\\[\\d{1,2}]", "").strip();
            sb.append("Asistente: ").append(r.length() > 400 ? r.substring(0, 400) + "…" : r).append('\n');
        }
        sb.append("\nÚltima pregunta: ").append(pregunta.strip());
        sb.append("\n\nPregunta reescrita:");
        return sb.toString();
    }

    /** Limpia lo que devuelve la IA al reescribir: una sola línea, sin comillas ni prefijos. */
    public static String limpiarReformulada(String texto, String original) {
        if (texto == null || texto.isBlank()) return original;
        String linea = texto.strip().lines().filter(l -> !l.isBlank()).findFirst().orElse(original).strip();
        linea = linea.replaceFirst("(?i)^pregunta reescrita:\\s*", "").replaceAll("^[\"«“']+|[\"»”']+$", "").strip();
        return linea.length() < 4 || linea.length() > 400 ? original : linea;
    }

    /** Números de fragmento que la respuesta cita y que existen de verdad (descarta citas inventadas). */
    public static Set<Integer> citas(String respuesta, int numFuentes) {
        Set<Integer> resultado = new LinkedHashSet<>();
        Matcher m = CITA.matcher(respuesta);
        while (m.find()) {
            int n = Integer.parseInt(m.group(1));
            if (n >= 1 && n <= numFuentes) {
                resultado.add(n);
            }
        }
        return resultado;
    }

    public static boolean esRechazo(String respuesta) {
        return Normalizar.texto(respuesta).contains(Normalizar.texto("no lo encuentro"));
    }
}
