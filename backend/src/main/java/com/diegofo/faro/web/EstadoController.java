package com.diegofo.faro.web;

import com.diegofo.faro.documentos.DocumentoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.util.Map;

/** Para la cabecera de la web: ¿está Ollama encendido?, ¿qué modelos se usan?, ¿cuántos documentos hay? */
@RestController
public class EstadoController {

    private final DocumentoService documentos;
    private final RestClient ollama;
    private final String modeloChat;
    private final String modeloEmbeddings;

    public EstadoController(DocumentoService documentos,
                            @Value("${spring.ai.ollama.base-url}") String urlOllama,
                            @Value("${spring.ai.ollama.chat.options.model}") String modeloChat,
                            @Value("${spring.ai.ollama.embedding.options.model}") String modeloEmbeddings) {
        this.documentos = documentos;
        this.ollama = RestClient.create(urlOllama);
        this.modeloChat = modeloChat;
        this.modeloEmbeddings = modeloEmbeddings;
    }

    @GetMapping("/api/estado")
    public Map<String, Object> estado() {
        boolean conectado;
        try {
            ollama.get().uri("/api/version").retrieve().toBodilessEntity();
            conectado = true;
        } catch (Exception e) {
            conectado = false;
        }
        var lista = documentos.listar();
        return Map.<String, Object>of(
                "ollama", conectado,
                "modeloChat", modeloChat,
                "modeloEmbeddings", modeloEmbeddings,
                "documentos", lista.size(),
                "fragmentos", lista.stream().mapToInt(d -> d.fragmentos()).sum());
    }
}
