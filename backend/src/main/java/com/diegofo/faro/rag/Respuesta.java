package com.diegofo.faro.rag;

import java.util.List;
import java.util.Set;

public record Respuesta(String texto, List<Fuente> fuentes, Set<Integer> citadas, boolean rechazada, long ms) {
}
