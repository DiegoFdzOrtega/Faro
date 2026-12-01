package com.diegofo.faro.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InstruccionesTest {

    private final List<Fuente> fuentes = List.of(
            new Fuente(1, "a", "Plan APPCC.md", "Temperaturas", null, null, null, "Las cámaras entre 0 y 4 °C.", 0.8),
            new Fuente(2, "b", "Manual.pdf", null, 7, null, null, "El fichaje se hace con la app.", 0.6));

    @Test
    void elMensajeNumeraLosFragmentosConSuOrigen() {
        String mensaje = Instrucciones.mensaje("¿A qué temperatura?", fuentes);

        assertThat(mensaje)
                .contains("[1] Plan APPCC.md > Temperaturas")
                .contains("[2] Manual.pdf (página 7)")
                .endsWith("Pregunta: ¿A qué temperatura?");
    }

    @Test
    void enLosVideosIndicaElMinuto() {
        String mensaje = Instrucciones.mensaje("¿Qué hago con un alérgico?", List.of(
                new Fuente(1, "v", "Formación sala.mp4", null, null, 754.2, 790.0, "Avisa al encargado.", 0.7)));

        assertThat(mensaje).contains("[1] Formación sala.mp4 (vídeo, minuto 12:34)");
    }

    @Test
    void soloCuentaLasCitasQueExisten() {
        assertThat(Instrucciones.citas("Entre 0 y 4 °C [1]. Ver también [2] y [9].", 2)).containsExactly(1, 2);
        assertThat(Instrucciones.citas("Sin citas", 2)).isEmpty();
    }

    @Test
    void detectaElRechazoAunqueCambienMayusculasOTildes() {
        assertThat(Instrucciones.esRechazo("NO LO ENCUENTRO en los documentos")).isTrue();
        assertThat(Instrucciones.esRechazo("Las cámaras van entre 0 y 4 °C [1].")).isFalse();
    }

    @Test
    void laReformulacionLlevaLaConversacionSinCitas() {
        String m = Instrucciones.mensajeReformular(
                List.of(new TurnoAnterior("¿Cuántos días de vacaciones tengo?", "30 días naturales [1].")),
                "¿y si me caso?");

        assertThat(m)
                .contains("Usuario: ¿Cuántos días de vacaciones tengo?")
                .contains("Asistente: 30 días naturales .")
                .doesNotContain("[1]")
                .contains("Última pregunta: ¿y si me caso?");
    }

    @Test
    void limpiaLoQueDevuelveLaIaAlReformular() {
        assertThat(Instrucciones.limpiarReformulada("Pregunta reescrita: «¿Cuántos días de permiso tengo si me caso?»\nExplicación...", "¿y si me caso?"))
                .isEqualTo("¿Cuántos días de permiso tengo si me caso?");
        assertThat(Instrucciones.limpiarReformulada("   ", "¿y si me caso?")).isEqualTo("¿y si me caso?");
    }
}
