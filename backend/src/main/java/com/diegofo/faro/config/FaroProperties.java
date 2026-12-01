package com.diegofo.faro.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * @param datos                 carpeta donde se guardan documentos, índice y catálogo
 * @param fragmentosPorPregunta cuántos fragmentos se le pasan a la IA
 * @param similitudMinima       umbral para considerar relevante un fragmento (0-1)
 * @param documentosDemo        cargar los documentos de Grupo Brasa si no hay ninguno
 * @param whisper               cómo se transcriben los vídeos y audios
 */
@ConfigurationProperties(prefix = "faro")
public record FaroProperties(Path datos, int fragmentosPorPregunta, double similitudMinima, boolean documentosDemo,
                             Whisper whisper) {

    public FaroProperties {
        if (whisper == null) whisper = new Whisper(null, null, null, null);
    }

    /**
     * @param python      comando para lanzar Python ("python", "py" o la ruta a un .venv)
     * @param modelo      modelo de Whisper: tiny, base, small, medium, large-v3 (más grande = más preciso y más lento)
     * @param idioma      idioma del audio ("es"); vacío para que lo detecte solo
     * @param dispositivo cpu o cuda (gráfica NVIDIA)
     */
    public record Whisper(String python, String modelo, String idioma, String dispositivo) {
        public Whisper {
            if (python == null || python.isBlank()) python = "python";
            if (modelo == null || modelo.isBlank()) modelo = "small";
            if (idioma == null) idioma = "es";
            if (dispositivo == null || dispositivo.isBlank()) dispositivo = "cpu";
        }
    }
}
