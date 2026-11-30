package com.diegofo.faro.evaluacion;

import java.util.List;

/**
 * @param recuperacion la búsqueda trajo el documento correcto (null si la pregunta debía rechazarse)
 * @param citaCorrecta la respuesta cita un fragmento del documento correcto
 * @param correcta     la respuesta contiene lo esperado, o rechaza cuando debe
 */
public record ResultadoCaso(int n, String pregunta, String documentoEsperado, String respuesta,
                            List<String> documentosEncontrados, Boolean recuperacion, Boolean citaCorrecta,
                            boolean correcta, List<String> faltan, long ms) {
}
