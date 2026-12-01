package com.diegofo.faro.rag;

/**
 * Lo que va llegando al navegador mientras la IA responde:
 * si es una pregunta de seguimiento, "reformulada" (cómo la ha entendido); después "fuentes", luego muchos "texto" (palabra a palabra) y al final "fin". Si algo falla, "error".
 */
public record EventoRespuesta(String tipo, Object datos) {

    public static EventoRespuesta reformulada(String pregunta) {
        return new EventoRespuesta("reformulada", pregunta);
    }

    /** Al resumir un vídeo entero: por qué parte va ({hecho, total, documento}). */
    public static EventoRespuesta progreso(Object datos) {
        return new EventoRespuesta("progreso", datos);
    }

    public static EventoRespuesta fuentes(Object fuentes) {
        return new EventoRespuesta("fuentes", fuentes);
    }

    public static EventoRespuesta texto(String trozo) {
        return new EventoRespuesta("texto", trozo);
    }

    public static EventoRespuesta fin(Object resumen) {
        return new EventoRespuesta("fin", resumen);
    }

    public static EventoRespuesta error(String mensaje) {
        return new EventoRespuesta("error", mensaje);
    }
}
