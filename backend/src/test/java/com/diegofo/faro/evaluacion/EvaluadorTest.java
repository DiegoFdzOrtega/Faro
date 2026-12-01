package com.diegofo.faro.evaluacion;

import com.diegofo.faro.rag.Fuente;
import com.diegofo.faro.rag.Respuesta;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluadorTest {

    private final List<Fuente> fuentes = List.of(
            new Fuente(1, "a", "Plan APPCC.md", null, null, null, null, "Dos veces por turno.", 0.8),
            new Fuente(2, "b", "Manual de acogida.md", null, null, null, null, "Otra cosa.", 0.5));

    @Test
    void respuestaCorrectaConLaCitaBuena() {
        CasoPrueba caso = new CasoPrueba("¿Cuántas veces?", "Plan APPCC.md", List.of("dos|2"));
        Respuesta r = new Respuesta("Se apuntan 2 veces por turno [1].", fuentes, Set.of(1), false, 900);

        ResultadoCaso resultado = Evaluador.puntuar(1, caso, r);

        assertThat(resultado.correcta()).isTrue();
        assertThat(resultado.recuperacion()).isTrue();
        assertThat(resultado.citaCorrecta()).isTrue();
    }

    @Test
    void siFaltaElDatoClaveLaRespuestaEsIncorrecta() {
        CasoPrueba caso = new CasoPrueba("¿Qué freidora?", "Plan APPCC.md", List.of("freidora"));
        Respuesta r = new Respuesta("No estoy seguro [2].", fuentes, Set.of(2), false, 500);

        ResultadoCaso resultado = Evaluador.puntuar(1, caso, r);

        assertThat(resultado.correcta()).isFalse();
        assertThat(resultado.faltan()).containsExactly("freidora");
        assertThat(resultado.citaCorrecta()).isFalse();
    }

    @Test
    void unaPreguntaFueraDeLosDocumentosDebeRechazarse() {
        CasoPrueba caso = new CasoPrueba("¿Capital de Australia?", null, List.of());

        assertThat(Evaluador.puntuar(1, caso, new Respuesta("No lo encuentro en los documentos.", List.of(), Set.of(), true, 10)).correcta()).isTrue();
        assertThat(Evaluador.puntuar(2, caso, new Respuesta("Canberra.", fuentes, Set.of(), false, 10)).correcta()).isFalse();
    }

    @Test
    void elResumenCalculaLosPorcentajes() {
        List<ResultadoCaso> resultados = List.of(
                new ResultadoCaso(1, "a", "X", "", List.of("X"), true, true, true, List.of(), 1000),
                new ResultadoCaso(2, "b", "X", "", List.of(), false, false, false, List.of("y"), 3000),
                new ResultadoCaso(3, "c", null, "", List.of(), null, null, true, List.of(), 2000));

        Evaluador.Resumen resumen = Evaluador.resumir(resultados);

        assertThat(resumen.aciertoGlobal()).isEqualTo(67);
        assertThat(resumen.recuperacion()).isEqualTo(50);
        assertThat(resumen.rechazosCorrectos()).isEqualTo(100);
        assertThat(resumen.msMedio()).isEqualTo(2000);
    }
}
