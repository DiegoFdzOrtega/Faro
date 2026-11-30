package com.diegofo.faro.evaluacion;

import java.util.List;

/**
 * Una pregunta de prueba. Si documentoEsperado es null, la respuesta correcta es
 * reconocer que no está en los documentos (comprueba que la IA no se inventa nada).
 */
public record CasoPrueba(String pregunta, String documentoEsperado, List<String> palabrasClave) {

    public boolean debeRechazar() {
        return documentoEsperado == null;
    }
}
