package com.diegofo.faro.video;

import com.diegofo.faro.config.FaroProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/**
 * Transcribe en local lanzando el script de Python con faster-whisper (resources/whisper/transcribir.py).
 * El script va escribiendo una línea JSON por frase, así se puede enseñar el progreso en la web.
 */
@Component
public class TranscriptorWhisper {

    private static final Logger log = LoggerFactory.getLogger(TranscriptorWhisper.class);

    private final FaroProperties.Whisper config;
    private final Path script;
    private final Path registro;
    private final ObjectMapper json = new ObjectMapper();

    public TranscriptorWhisper(FaroProperties props) throws IOException {
        this.config = props.whisper();
        Path carpeta = Files.createDirectories(props.datos().resolve("whisper"));
        this.script = carpeta.resolve("transcribir.py");
        this.registro = carpeta.resolve("ultima-transcripcion.log");
        // Se copia fuera del .jar para que Python pueda ejecutarlo
        try (InputStream in = new ClassPathResource("whisper/transcribir.py").getInputStream()) {
            Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * @param progreso   recibe de 0 a 1 según avanza
     * @param alArrancar recibe el proceso, para poder pararlo si se borra el vídeo a medias
     */
    public List<Segmento> transcribir(Path archivo, DoubleConsumer progreso, Consumer<Process> alArrancar) {
        List<String> comando = new ArrayList<>(Arrays.asList(config.python().trim().split("\\s+")));
        comando.addAll(List.of(script.toString(), archivo.toString(),
                "--modelo", config.modelo(), "--idioma", config.idioma(), "--dispositivo", config.dispositivo()));

        Process proceso;
        try {
            proceso = new ProcessBuilder(comando)
                    .redirectError(ProcessBuilder.Redirect.to(registro.toFile()))
                    .start();
        } catch (IOException e) {
            throw new TranscripcionException("No encuentro Python («" + config.python() + "»). Instálalo o indica la ruta con FARO_PYTHON.");
        }
        alArrancar.accept(proceso);

        List<Segmento> segmentos = new ArrayList<>();
        double duracion = 0;
        String error = null;
        boolean terminado = false;
        try (BufferedReader lector = new BufferedReader(new InputStreamReader(proceso.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = lector.readLine()) != null) {
                if (!linea.startsWith("{")) continue;
                JsonNode e = json.readTree(linea);
                switch (e.path("tipo").asText()) {
                    case "info" -> duracion = e.path("duracion").asDouble();
                    case "segmento" -> {
                        Segmento s = new Segmento(e.path("inicio").asDouble(), e.path("fin").asDouble(), e.path("texto").asText());
                        segmentos.add(s);
                        if (duracion > 0) progreso.accept(Math.min(0.99, s.fin() / duracion));
                    }
                    case "error" -> error = e.path("mensaje").asText();
                    case "fin" -> terminado = true;
                    default -> { }
                }
            }
            int salida = proceso.waitFor();
            if (error != null) throw new TranscripcionException(error);
            if (salida != 0 || !terminado) {
                throw new TranscripcionException("Whisper se ha cerrado sin terminar (código " + salida + "). " + finDelRegistro());
            }
        } catch (IOException e) {
            throw new TranscripcionException("No se pudo leer la transcripción: " + e.getMessage());
        } catch (InterruptedException e) {
            proceso.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new TranscripcionException("Transcripción cancelada");
        }
        log.info("Transcrito {}: {} frases", archivo.getFileName(), segmentos.size());
        return segmentos;
    }

    private String finDelRegistro() {
        try {
            List<String> lineas = Files.readAllLines(registro, StandardCharsets.UTF_8).stream().filter(l -> !l.isBlank()).toList();
            return lineas.isEmpty() ? "" : lineas.get(lineas.size() - 1);
        } catch (IOException | RuntimeException e) {
            return "";
        }
    }
}
