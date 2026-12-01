package com.diegofo.faro.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResumenesTest {

    @Test
    void reconoceLasPeticionesDeResumen() {
        for (String p : List.of("hazme un resumen del vídeo", "Resúmeme la clase", "¿De qué trata el vídeo?",
                "¿qué ha hecho en la clase?", "¿Qué se ha explicado hoy?", "dame los puntos clave", "resumen")) {
            assertThat(Resumenes.pideResumen(p)).as(p).isTrue();
        }
    }

    @Test
    void noConfundeUnaPreguntaNormalConUnResumen() {
        for (String p : List.of("¿Cuántos días de vacaciones tengo?", "¿Qué hago si un cliente es alérgico?",
                "¿qué es un intent en Android?")) {
            assertThat(Resumenes.pideResumen(p)).as(p).isFalse();
        }
    }

    private static final Resumenes.Grabacion CLASE = new Resumenes.Grabacion("a", "TAMEDAM2Multimedia-9-11-2026.mp4", 100);
    private static final Resumenes.Grabacion FORMACION = new Resumenes.Grabacion("b", "Formación de sala.mp4", 200);

    @Test
    void eligeLaGrabacionQueSeNombra() {
        assertThat(Resumenes.elegir("resúmeme la clase de multimedia", List.of(CLASE, FORMACION)).orElseThrow()).isEqualTo(CLASE);
        assertThat(Resumenes.elegir("¿de qué trata la formación de sala?", List.of(CLASE, FORMACION)).orElseThrow()).isEqualTo(FORMACION);
    }

    @Test
    void siNoNombraNingunaEligeLaMasReciente() {
        assertThat(Resumenes.elegir("hazme un resumen del vídeo", List.of(CLASE, FORMACION)).orElseThrow()).isEqualTo(FORMACION);
        assertThat(Resumenes.elegir("resumen", List.of())).isEmpty();
    }

    @Test
    void nuncaPasaDe24Partes() {
        assertThat(Resumenes.tamanoParte(10_000)).isEqualTo(4000);
        assertThat(Resumenes.tamanoParte(240_000)).isEqualTo(10_000);
    }

    @Test
    void elMensajeFinalNumeraLasPartesConSuMinuto() {
        String m = Resumenes.mensajeResumen("Clase.mp4", List.of("- Intro a Android", "- Intents"),
                List.of(new double[]{0, 250}, new double[]{250, 530}), "hazme un resumen");
        assertThat(m).contains("[1] (minuto 0:00–4:10)\n- Intro a Android").contains("[2] (minuto 4:10–8:50)").endsWith("Petición: hazme un resumen");
    }
}
