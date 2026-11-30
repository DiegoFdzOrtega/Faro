import { lugar, titulo, urlOriginal, type Fuente } from './api'
import { subrayar } from './subrayado'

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
        <p>Pulsa una cita subrayada de la respuesta para ver el texto exacto del documento.</p>
      </aside>
    )
  }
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
      <div className="papel">
        {parrafos.map((frases, i) => (
          <p key={i}>
            {frases.map((f, j) => (f.marcado ? <mark key={j}>{f.texto}</mark> : <span key={j}>{f.texto}</span>))}
          </p>
        ))}
      </div>
      <div className="hoja-pie">
        <a className="boton-secundario" href={urlOriginal(fuente)} target="_blank" rel="noreferrer">
          {esPdf && fuente.pagina ? `Abrir el PDF en la página ${fuente.pagina}` : 'Abrir el documento completo'}
        </a>
        <p className="parecido">
          Parecido con tu pregunta: {Math.round(fuente.similitud * 100)} %
          <span className="medidor" aria-hidden="true"><span style={{ width: `${Math.round(fuente.similitud * 100)}%` }} /></span>
        </p>
      </div>
    </aside>
  )
}
