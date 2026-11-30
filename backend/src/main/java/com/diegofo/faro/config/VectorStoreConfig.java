package com.diegofo.faro.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/**
 * Índice vectorial sin base de datos: vive en memoria y se guarda en datos/vectores.json.
 * Para producción se cambiaría por pgvector sin tocar el resto del código (misma interfaz VectorStore).
 */
@Configuration
public class VectorStoreConfig {

    @Bean
    SimpleVectorStore vectorStore(EmbeddingModel embeddingModel, FaroProperties props) throws IOException {
        Files.createDirectories(props.datos());
        SimpleVectorStore store = SimpleVectorStore.builder(embeddingModel).build();
        File fichero = props.datos().resolve("vectores.json").toFile();
        if (fichero.exists()) {
            store.load(fichero);
        }
        return store;
    }
}
