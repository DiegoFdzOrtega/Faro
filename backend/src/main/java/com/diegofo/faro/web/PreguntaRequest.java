package com.diegofo.faro.web;

import com.diegofo.faro.rag.TurnoAnterior;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/** historial: las últimas preguntas y respuestas, para entender preguntas como "¿y si es festivo?". */
public record PreguntaRequest(@NotBlank @Size(max = 500) String pregunta, @Valid @Size(max = 6) List<TurnoAnterior> historial) {

    public List<TurnoAnterior> historialOVacio() {
        return historial == null ? List.of() : historial;
    }
}
