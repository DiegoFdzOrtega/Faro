package com.diegofo.faro.evaluacion;

import com.diegofo.faro.rag.Fuente;
import com.diegofo.faro.rag.Normalizar;
import com.diegofo.faro.rag.Respuesta;

import java.util.List;

/** Puntúa una respuesta contra lo esperado. Código puro, probado con tests unitarios. */
public final class Evaluador {

    private Evaluador() {
    }

    public static ResultadoCaso puntuar(int n, CasoPrueba caso, Respuesta r) {
        List<String> encontrados = r.fuentes().stream().map(Fuente::documento).distinct().toList();

        if (caso.debeRechazar()) {
            return new ResultadoCaso(n, caso.pregunta(), null, r.texto(), encontrados, null, null,
                    r.rechazada(), List.of(), r.ms());
        }

        boolean recuperacion = encontrados.stream().anyMatch(d -> d.equalsIgnoreCase(caso.documentoEsperado()));
        boolean citaCorrecta = r.citadas().stream()
                .map(i -> r.fuentes().get(i - 1).documento())
                .anyMatch(d -> d.equalsIgnoreCase(caso.documentoEsperado()));
        String respuesta = Normalizar.texto(r.texto());
        // "dos|2" significa que vale cualquiera de las dos formas
        List<String> faltan = caso.palabrasClave().stream()
                .filter(p -> java.util.Arrays.stream(p.split("\\|"))
                        .noneMatch(alternativa -> respuesta.contains(Normalizar.texto(alternativa.strip()))))
                .toList();
        boolean correcta = !r.rechazada() && faltan.isEmpty();

        return new ResultadoCaso(n, caso.pregunta(), caso.documentoEsperado(), r.texto(), encontrados,
                recuperacion, citaCorrecta, correcta, faltan, r.ms());
    }

    /** Porcentajes finales a partir de todos los casos. */
    public static Resumen resumir(List<ResultadoCaso> resultados) {
        List<ResultadoCaso> conRespuesta = resultados.stream().filter(r -> r.recuperacion() != null).toList();
        List<ResultadoCaso> deRechazo = resultados.stream().filter(r -> r.recuperacion() == null).toList();
        return new Resumen(
                resultados.size(),
                pct(resultados.stream().filter(ResultadoCaso::correcta).count(), resultados.size()),
                pct(conRespuesta.stream().filter(ResultadoCaso::recuperacion).count(), conRespuesta.size()),
                pct(conRespuesta.stream().filter(r -> Boolean.TRUE.equals(r.citaCorrecta())).count(), conRespuesta.size()),
                pct(deRechazo.stream().filter(ResultadoCaso::correcta).count(), deRechazo.size()),
                resultados.isEmpty() ? 0 : Math.round(resultados.stream().mapToLong(ResultadoCaso::ms).average().orElse(0)));
    }

    private static int pct(long aciertos, int total) {
        return total == 0 ? 0 : (int) Math.round(aciertos * 100.0 / total);
    }

    /** Todos los porcentajes van de 0 a 100. */
    public record Resumen(int casos, int aciertoGlobal, int recuperacion, int citasCorrectas, int rechazosCorrectos,
                          long msMedio) {
    }
}
