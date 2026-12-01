import { useRef } from 'react'
import { esAudio, lugar, tiempo, titulo, urlOriginal, urlTranscripcion, type Fuente } from './api'
import { subrayar } from './subrayado'

/** Vídeo o audio que empieza justo en el tramo citado. */
function Reproductor({ fuente }: { fuente: Fuente }) {
  const medio = useRef<HTMLVideoElement & HTMLAudioElement>(null)
  const inicio = fuente.inicio ?? 0
  const src = `/api/documentos/${fuente.documentoId}/original`

  const irAlInicio = () => {
    const m = medio.current
    if (!m) return
    m.currentTime = inicio
    void m.play().catch(() => { /* el navegador puede bloquear el autoplay: basta con pulsar play */ })
  }

  const comun = {
    ref: medio,
    src,
    controls: true,
    preload: 'metadata' as const,
    onLoadedMetadata: () => { if (medio.current) medio.current.currentTime = inicio },
  }

  return (
    <div className="reproductor">
      {esAudio(fuente.documento)
        ? <audio {...comun} aria-label={`Audio de ${titulo(fuente.documento)}`} />
        : <video {...comun} playsInline aria-label={`Vídeo de ${titulo(fuente.documento)}`} />}
      <button type="button" className="boton-secundario" onClick={irAlInicio}>
        Reproducir desde el {tiempo(inicio)}
      </button>
    </div>
  )
}

/** La hoja del documento: el pasaje citado con las frases que usa la respuesta subrayadas. */
export function Hoja({ fuente, respuesta, pregunta, alCerrar }: {
  fuente: Fuente | null
  respuesta: string
  pregunta: string
  alCerrar: () => void
}) {
  if (!fuente) {
    return (
      <aside className="hoja vacia" aria-label="Fuente">
        <p>Pulsa una cita subrayada de la respuesta para ver el texto exacto del documento, o el vídeo en el minuto citado.</p>
      </aside>
    )
  }
  const esMultimedia = fuente.inicio != null
  // Las partes de un resumen no salen de una búsqueda: no tiene sentido hablar de «parecido»
  const esResumen = fuente.similitud === 0
  // El fragmento empieza con el título de la sección (se añade al indexar): no lo repetimos
  const cuerpo = fuente.seccion && fuente.texto.startsWith(fuente.seccion)
    ? fuente.texto.slice(fuente.seccion.length).trim()
    : fuente.texto
  const parrafos = subrayar(cuerpo, respuesta, pregunta)
  const esPdf = /\.pdf$/i.test(fuente.documento)

  return (
    <aside className="hoja" aria-label={`Fuente ${fuente.n}`} key={`${fuente.documentoId}-${fuente.n}-${fuente.texto.length}`}>
      <div className="hoja-cabeza">
        <span className="hoja-n">{fuente.n}</span>
        <div>
          <h2>{titulo(fuente.documento)}</h2>
          {lugar(fuente) && <p>{lugar(fuente)}</p>}
        </div>
        <button type="button" className="quitar" onClick={alCerrar} aria-label="Cerrar fuente">×</button>
      </div>
      {esMultimedia && <Reproductor fuente={fuente} />}
      <div className={'papel' + (esMultimedia ? ' transcripcion' : '')}>
        {esMultimedia && <p className="papel-rotulo">{esResumen ? 'Notas de esta parte' : 'Lo que se dice en este tramo'}</p>}
        {parrafos.map((frases, i) => (
          <p key={i}>
            {frases.map((f, j) => (f.marcado ? <mark key={j}>{f.texto}</mark> : <span key={j}>{f.texto}</span>))}
          </p>
        ))}
      </div>
      <div className="hoja-pie">
        {esMultimedia ? (
          <a className="boton-secundario" href={urlTranscripcion(fuente.documentoId)} target="_blank" rel="noreferrer">
            Ver la transcripción completa
          </a>
        ) : (
          <a className="boton-secundario" href={urlOriginal(fuente)} target="_blank" rel="noreferrer">
            {esPdf && fuente.pagina ? `Abrir el PDF en la página ${fuente.pagina}` : 'Abrir el documento completo'}
          </a>
        )}
        {!esResumen && (
          <p className="parecido">
            Parecido con tu pregunta: {Math.round(fuente.similitud * 100)} %
            <span className="medidor" aria-hidden="true"><span style={{ width: `${Math.round(fuente.similitud * 100)}%` }} /></span>
          </p>
        )}
      </div>
    </aside>
  )
}
