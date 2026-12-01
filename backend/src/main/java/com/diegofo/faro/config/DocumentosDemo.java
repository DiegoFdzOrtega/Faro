package com.diegofo.faro.config;

import com.diegofo.faro.documentos.DocumentoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * La primera vez que arranca, indexa los documentos internos de "Grupo Brasa",
 * un grupo de restaurantes ficticio, para que la demo tenga contenido desde el principio.
 */
@Component
public class DocumentosDemo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DocumentosDemo.class);

    private final DocumentoService documentos;
    private final FaroProperties props;

    public DocumentosDemo(DocumentoService documentos, FaroProperties props) {
        this.documentos = documentos;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        documentos.reanudarPendientes();
        if (!props.documentosDemo() || !documentos.listar().isEmpty()) {
            return;
        }
        Resource[] demo = new PathMatchingResourcePatternResolver().getResources("classpath:demo/*.md");
        log.info("Indexando {} documentos de ejemplo de Grupo Brasa (la primera vez tarda un poco)...", demo.length);
        for (Resource r : demo) {
            try {
                documentos.subir(r.getFilename(), r.getContentAsByteArray(), true);
            } catch (Exception e) {
                log.warn("No se pudo indexar {}: {}. ¿Está Ollama abierto?", r.getFilename(), e.getMessage());
                return;
            }
        }
    }
}
