import { useRef, useState } from 'react'
import { api, tiempo, titulo, type Documento } from './api'

const TIPOS: Record<Documento['tipo'], string> = { pdf: 'PDF', md: 'Markdown', txt: 'Texto', video: 'Vídeo', audio: 'Audio' }
const ACEPTA = '.pdf,.md,.markdown,.txt,.mp4,.webm,.mov,.mkv,.m4v,.mp3,.m4a,.wav,.ogg,.opus,.flac,.aac'

function detalle(d: Documento) {
  const partes = [TIPOS[d.tipo]]
  if (d.paginas) partes.push(`${d.paginas} págs.`)
  if (d.duracion) partes.push(tiempo(d.duracion))
  partes.push(`${d.fragmentos} fragmentos`)
  return partes.join(', ')
}

function Progreso({ valor, etiqueta }: { valor: number; etiqueta: string }) {
  const pct = Math.round(valor * 100)
  return (
    <span className="progreso" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={pct} aria-label={etiqueta}>
      <span style={{ width: `${pct}%` }} />
    </span>
  )
}

export function Estanteria({ documentos, alCambiar }: { documentos: Documento[]; alCambiar: () => void }) {
  const entrada = useRef<HTMLInputElement>(null)
  const [subiendo, setSubiendo] = useState<{ nombre: string; progreso: number } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [encima, setEncima] = useState(false)

  async function subir(archivos: FileList | null) {
    if (!archivos?.length) return
    setError(null)
    for (const archivo of Array.from(archivos)) {
      setSubiendo({ nombre: archivo.name, progreso: 0 })
      try {
        await api.subir(archivo, (p) => setSubiendo({ nombre: archivo.name, progreso: p }))
        alCambiar()
      } catch (e) {
        setError(`${archivo.name}: ${(e as Error).message}`)
      }
    }
    setSubiendo(null)
    alCambiar()
  }

  async function borrar(d: Documento) {
    const aviso = d.estado === 'transcribiendo'
      ? `¿Quitar «${titulo(d.nombre)}»? Se parará la transcripción.`
      : `¿Quitar «${titulo(d.nombre)}»? Faro dejará de usarlo para responder.`
    if (!window.confirm(aviso)) return
    try {
      await api.borrar(d.id)
      alCambiar()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  async function reintentar(d: Documento) {
    try {
      await api.reintentar(d.id)
      alCambiar()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  // Mientras sube, el archivo grande aún no está en el servidor; después, el servidor lee o transcribe
  const esperandoServidor = subiendo && subiendo.progreso >= 1

  return (
    <aside className="estanteria" aria-label="Documentos y vídeos">
      <div className="estanteria-cabeza">
        <h2>Documentos</h2>
        {documentos.length > 0 && <span>{documentos.length}</span>}
      </div>
      <p className="nota-lateral">Faro solo responde con lo que hay aquí.</p>

      <ul className="lomos">
        {documentos.map((d) => (
          <li key={d.id} className={'lomo' + (d.estado !== 'listo' ? ' ' + d.estado : '')}>
            <span className={'tipo tipo-' + d.tipo} aria-hidden="true">{d.tipo === 'video' ? 'vídeo' : d.tipo}</span>
            <div className="lomo-texto">
              <strong>{titulo(d.nombre)}{d.demo && <span className="etiqueta-demo" title="Documento ficticio de Grupo Brasa para la demostración">ejemplo</span>}</strong>
              {d.estado === 'transcribiendo' ? (
                <>
                  <small role="status">
                    {d.progreso ? `Transcribiendo… ${Math.round(d.progreso * 100)} %` : 'En cola para transcribir…'}
                  </small>
                  <Progreso valor={d.progreso ?? 0} etiqueta={`Transcripción de ${titulo(d.nombre)}`} />
                </>
              ) : d.estado === 'error' ? (
                <>
                  <small className="lomo-error">{d.error ?? 'No se pudo transcribir'}</small>
                  <button type="button" className="enlace" onClick={() => void reintentar(d)}>Reintentar</button>
                </>
              ) : (
                <small>{detalle(d)}</small>
              )}
            </div>
            <button type="button" className="quitar" onClick={() => void borrar(d)} aria-label={`Quitar ${titulo(d.nombre)}`} title="Quitar">×</button>
          </li>
        ))}
      </ul>

      <div
        className={'buzon' + (encima ? ' encima' : '') + (subiendo ? ' ocupado' : '')}
        onDragOver={(e) => { e.preventDefault(); setEncima(true) }}
        onDragLeave={() => setEncima(false)}
        onDrop={(e) => { e.preventDefault(); setEncima(false); void subir(e.dataTransfer.files) }}
      >
        {subiendo ? (
          <>
            <p role="status">
              {esperandoServidor ? 'Leyendo' : `Subiendo ${Math.round(subiendo.progreso * 100)} %`} <b>{subiendo.nombre}</b>…
            </p>
            {!esperandoServidor && <Progreso valor={subiendo.progreso} etiqueta={`Subida de ${subiendo.nombre}`} />}
          </>
        ) : (
          <>
            <p>Arrastra aquí un PDF, Markdown, TXT, un vídeo o un audio</p>
            <button type="button" className="boton-secundario" onClick={() => entrada.current?.click()}>Elegir archivo</button>
          </>
        )}
        <input ref={entrada} type="file" accept={ACEPTA} multiple hidden onChange={(e) => { void subir(e.target.files); e.target.value = '' }} />
      </div>
      <p className="nota-lateral">Los vídeos se transcriben en tu ordenador con Whisper; según su duración, puede tardar unos minutos.</p>
      {error && <p className="aviso-error" role="alert">{error}</p>}
    </aside>
  )
}
