import { useRef, useState } from 'react'
import { api, titulo, type Documento } from './api'

const TIPOS: Record<Documento['tipo'], string> = { pdf: 'PDF', md: 'Markdown', txt: 'Texto' }

export function Estanteria({ documentos, alCambiar }: { documentos: Documento[]; alCambiar: () => void }) {
  const entrada = useRef<HTMLInputElement>(null)
  const [subiendo, setSubiendo] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [encima, setEncima] = useState(false)

  async function subir(archivos: FileList | null) {
    if (!archivos?.length) return
    setError(null)
    for (const archivo of Array.from(archivos)) {
      setSubiendo(archivo.name)
      try {
        await api.subir(archivo)
      } catch (e) {
        setError(`${archivo.name}: ${(e as Error).message}`)
      }
    }
    setSubiendo(null)
    alCambiar()
  }

  async function borrar(d: Documento) {
    if (!window.confirm(`¿Quitar «${titulo(d.nombre)}»? Faro dejará de usarlo para responder.`)) return
    try {
      await api.borrar(d.id)
      alCambiar()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  return (
    <aside className="estanteria" aria-label="Documentos">
      <div className="estanteria-cabeza">
        <h2>Documentos</h2>
        {documentos.length > 0 && <span>{documentos.length}</span>}
      </div>
      <p className="nota-lateral">Faro solo responde con lo que hay aquí.</p>

      <ul className="lomos">
        {documentos.map((d) => (
          <li key={d.id} className="lomo">
            <span className={'tipo tipo-' + d.tipo} aria-hidden="true">{d.tipo}</span>
            <div className="lomo-texto">
              <strong>{titulo(d.nombre)}{d.demo && <span className="etiqueta-demo" title="Documento ficticio de Grupo Brasa para la demostración">ejemplo</span>}</strong>
              <small>
                {TIPOS[d.tipo]}{d.paginas ? `, ${d.paginas} págs.` : ''}, {d.fragmentos} fragmentos
              </small>
            </div>
            <button type="button" className="quitar" onClick={() => borrar(d)} aria-label={`Quitar ${titulo(d.nombre)}`} title="Quitar">×</button>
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
          <p role="status">Leyendo e indexando <b>{subiendo}</b>…</p>
        ) : (
          <>
            <p>Arrastra aquí un PDF, Markdown o TXT</p>
            <button type="button" className="boton-secundario" onClick={() => entrada.current?.click()}>Elegir archivo</button>
          </>
        )}
        <input ref={entrada} type="file" accept=".pdf,.md,.markdown,.txt" multiple hidden onChange={(e) => { void subir(e.target.files); e.target.value = '' }} />
      </div>
      {error && <p className="aviso-error" role="alert">{error}</p>}
    </aside>
  )
}
