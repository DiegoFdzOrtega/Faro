package com.diegofo.faro.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * @param datos                 carpeta donde se guardan documentos, índice y catálogo
 * @param fragmentosPorPregunta cuántos fragmentos se le pasan a la IA
 * @param similitudMinima       umbral para considerar relevante un fragmento (0-1)
 * @param documentosDemo        cargar los documentos de Grupo Brasa si no hay ninguno
 */
@ConfigurationProperties(prefix = "faro")
public record FaroProperties(Path datos, int fragmentosPorPregunta, double similitudMinima, boolean documentosDemo) {
}
