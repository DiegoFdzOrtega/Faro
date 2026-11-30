# Faro

**Pregunta a los documentos de tu empresa y te responde citando de dónde lo saca.**

Faro es un asistente con IA que contesta preguntas del equipo usando solo los documentos internos (manuales, protocolos, normativa, políticas). Cada dato de la respuesta lleva una cita; al pulsarla se abre el documento con el pasaje exacto subrayado. Si la respuesta no está en los documentos, lo dice en lugar de inventársela.

Todo funciona con **IA local (Ollama)**: los documentos no salen del ordenador, algo clave para cualquier empresa con datos internos o personales.

![Faro respondiendo en directo y abriendo la fuente citada](docs/capturas/demo.gif)

## Capturas

| | |
|---|---|
| ![Respuesta con citas y el pasaje subrayado](docs/capturas/respuesta-y-fuente.png) | ![Pregunta de seguimiento](docs/capturas/pregunta-de-seguimiento.png) |
| **Respuesta con citas.** Al pulsar una cita se abre el documento con solo las frases usadas subrayadas. | **Preguntas de seguimiento.** "¿y después qué hay que hacer?" se entiende con el contexto de la conversación. |
| ![Modo noche](docs/capturas/modo-noche.png) | ![Examen de calidad](docs/capturas/calidad.png) |
| **Modo noche**, que sigue al de tu sistema y recuerda tu elección. | **Calidad.** Un examen de 12 preguntas mide cuánto acierta y si sabe decir que no. |

## Qué hace

- **Sube PDF, Markdown o TXT** y Faro los lee, los parte en fragmentos y los indexa para búsqueda semántica.
- **Responde en directo**, palabra a palabra, con citas `[1]` a cada fragmento usado.
- **Muestra la fuente** de cada cita: documento, sección y página, con **subrayadas solo las frases** de las que sale la respuesta, y un botón para **abrir el PDF original en esa página**.
- **Entiende preguntas de seguimiento:** después de "¿Cuántos días de vacaciones tengo?" puedes preguntar "¿y si me caso?". Faro la reescribe con el contexto de la conversación antes de buscar y te enseña cómo la ha entendido.
- **No se inventa nada:** si ningún fragmento es relevante, ni siquiera le pregunta a la IA y responde «No lo encuentro en los documentos».
- **Mide su propia calidad:** un examen de preguntas con respuesta conocida calcula cuántas acierta, si encuentra el documento correcto, si lo cita bien y si sabe decir que no cuando la pregunta no tiene respuesta en los documentos.

La demo trae los documentos internos de **Grupo Brasa**, un grupo de restaurantes ficticio: manual de acogida, protocolo de alérgenos, plan APPCC y política de vacaciones.

## Cómo funciona (RAG)

```
            INDEXAR                                   PREGUNTAR
PDF / MD / TXT                               "¿Qué hago si un cliente
     │                                         tiene una reacción?"
     ▼                                                │
Leer páginas ─► Fragmentar por secciones              ▼
     │          (~900 caracteres, con solape)   Embedding de la pregunta
     ▼                                                │
Embeddings con bge-m3 (Ollama) ──────► Índice ◄──── Búsqueda por similitud
                                      vectorial       (top 5, umbral 0,45)
                                                      │
                                     ┌── ninguno relevante ─► "No lo encuentro"
                                     ▼
                         Fragmentos numerados [1]…[5] + reglas
                                     │
                                     ▼
                         llama3.2 (Ollama) responde citando
                                     │
                                     ▼
                  Server-Sent Events: fuentes → texto → fin
```

## Stack

| Capa | Tecnología |
|---|---|
| Backend | Java 21, Spring Boot 3.5, **Spring AI** (Ollama, VectorStore, lector de PDF), Reactor |
| IA local | Ollama: `llama3.2` para responder y `bge-m3` (multilingüe) para los embeddings |
| Búsqueda | Índice vectorial con similitud coseno, persistido en disco |
| Tiempo real | Server-Sent Events: la respuesta llega palabra a palabra |
| Frontend | React 19, TypeScript, Vite, tipografías incluidas (Literata y Atkinson Hyperlegible): ninguna petición a internet |
| Calidad | JUnit 5 + AssertJ, evaluación automática del RAG, oxlint, GitHub Actions |

```
backend/src/main/java/com/diegofo/faro
├── documentos/   Lectura (PDF, MD, TXT), fragmentado, catálogo e indexado
├── rag/          Búsqueda, instrucciones a la IA, citas y respuesta en directo
├── evaluacion/   Examen de preguntas, puntuación y resumen
├── web/          API REST y SSE
└── config/       Índice vectorial, propiedades y documentos de ejemplo
```

La lógica que decide la calidad (cómo se fragmenta, cómo se le habla a la IA, cómo se leen las citas y cómo se puntúa) está en clases sin dependencias de Spring ni de la IA, y tiene tests unitarios.

## Cómo arrancarlo (Windows, sin Docker)

Necesitas **Java 21+**, **Node.js 22** y **[Ollama](https://ollama.com)** abierto.

```powershell
# Terminal 1: API
cd backend
.\maven.bat spring-boot:run

# Terminal 2: web
cd frontend
npm install
npm run dev
```

Abre http://localhost:5174. (La API usa el puerto 8090 y la web el 5174, así Faro y Mise Pro pueden estar abiertos a la vez.)

La primera vez tarda más:
- Maven se descarga solo (no hace falta instalarlo).
- Si no tienes los modelos, Spring AI los descarga de Ollama: `llama3.2` (2 GB) y `bge-m3` (1,2 GB).
- Se indexan los documentos de ejemplo de Grupo Brasa.

Los documentos y el índice se guardan en `backend/datos/`. Bórrala para empezar de cero.

### Configuración

| Variable | Por defecto | Para qué |
|---|---|---|
| `FARO_MODELO_CHAT` | `llama3.2` | Modelo que redacta las respuestas (prueba `qwen2.5:7b` si tu equipo puede) |
| `FARO_MODELO_EMBEDDINGS` | `bge-m3` | Modelo de embeddings |
| `OLLAMA_URL` | `http://localhost:11434` | Dónde está Ollama |
| `FARO_DATOS` | `./datos` | Carpeta de documentos e índice |

## API

| Método | Ruta | Para qué |
|---|---|---|
| GET | `/api/documentos` | Documentos indexados |
| POST | `/api/documentos` | Subir un documento (`multipart`, campo `archivo`) |
| GET | `/api/documentos/{id}/original` | El archivo original (en un PDF, añade `#page=N` para ir a una página) |
| DELETE | `/api/documentos/{id}` | Quitar un documento y sus fragmentos del índice |
| POST | `/api/preguntar` | Preguntar (con `historial` opcional). SSE: `reformulada`, `fuentes`, `texto`…, `fin` |
| POST | `/api/buscar` | Solo la búsqueda, sin IA: qué fragmentos encuentra una pregunta |
| GET | `/api/evaluacion/preguntas` | Las preguntas del examen |
| POST | `/api/evaluacion` | Pasar el examen. SSE: un `caso` por pregunta y un `resumen` |
| GET | `/api/estado` | Si Ollama está abierto, modelos y número de documentos |

Documentación interactiva en http://localhost:8090/swagger-ui.html.

## Tests

```powershell
cd backend
.\maven.bat verify
```

Los tests no necesitan Ollama: prueban el fragmentado (secciones, tamaños y solape), las instrucciones a la IA, la reescritura de preguntas de seguimiento, la lectura de citas (descarta las que se inventa), la detección de «no lo sé» y la puntuación del examen.

## Próximos pasos

- [ ] pgvector + Docker Compose para usarlo con muchos documentos
- [ ] Búsqueda híbrida (palabras clave + semántica) y reordenado de resultados
- [ ] Usuarios y permisos por documento (que cada uno vea solo lo suyo)
- [ ] OCR para PDF escaneados
- [ ] Guardar el histórico de evaluaciones para comparar modelos y ajustes

## Autor

**Diego Fernández Ortega**, Full Stack Developer.
[GitHub](https://github.com/DiegoFdzOrtega) · Diegofo@outlook.es
