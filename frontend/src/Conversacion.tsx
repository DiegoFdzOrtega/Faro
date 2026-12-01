import { useEffect, useRef, useState } from 'react'
import { api, lugar, titulo, type Fuente } from './api'
import { TextoRespuesta } from './Respuesta'

export interface Turno {
  id: number
  pregunta: string
  /** Cómo la ha entendido Faro si era una pregunta de seguimiento */
  reformulada?: string
  respuesta: string
  fuentes: Fuente[]
  citadas: number[]
  estado: 'buscando' | 'escribiendo' | 'hecho' | 'detenido' | 'error'
  ms?: number
  /** Al resumir un vídeo entero: por qué parte va */
  progreso?: { hecho: number; total: number; documento: string }
}

const SUGERENCIAS = [
  '¿Qué hago si un cliente tiene una reacción alérgica?',
  '¿Con cuánta antelación pido las vacaciones?',
  '¿A qué temperatura van las cámaras de refrigeración?',
  '¿Cómo se compensan las horas extra?',
]

const nombres = (fuentes: Fuente[]) => {
  const docs = [...new Set(fuentes.map((f) => titulo(f.documento)))]
  return docs.length <= 2 ? docs.join(' y ') : `${docs.slice(0, 2).join(', ')} y ${docs.length - 2} más`
}

/** Texto para copiar: la respuesta y, debajo, de dónde sale cada cita. */
function paraCopiar(t: Turno) {
  const fuentes = t.fuentes
    .filter((f) => t.citadas.includes(f.n))
    .map((f) => `[${f.n}] ${titulo(f.documento)}${lugar(f) ? `, ${lugar(f)}` : ''}`)
  return `${t.pregunta}\n\n${t.respuesta}${fuentes.length ? `\n\nFuentes:\n${fuentes.join('\n')}` : ''}`
}

export function Conversacion({ numDocumentos, numFragmentos, citaActiva, alCitar }: {
  numDocumentos: number
  numFragmentos: number
  citaActiva: { turno: number; n: number } | null
  alCitar: (turno: Turno, n: number) => void
}) {
  const [turnos, setTurnos] = useState<Turno[]>([])
  const [pregunta, setPregunta] = useState('')
  const [copiado, setCopiado] = useState<number | null>(null)
  const cancelar = useRef<AbortController | null>(null)
  const final = useRef<HTMLDivElement>(null)
  const ocupado = turnos.some((t) => t.estado === 'buscando' || t.estado === 'escribiendo')
  const hayDocumentos = numDocumentos > 0

  useEffect(() => {
    final.current?.scrollIntoView({ block: 'end', behavior: 'smooth' })
  }, [turnos])

  function actualizar(id: number, cambio: (t: Turno) => Turno) {
    setTurnos((ts) => ts.map((t) => (t.id === id ? cambio(t) : t)))
  }

  async function preguntar(texto: string) {
    const q = texto.trim()
    if (!q || ocupado) return
    const id = Date.now()
    // Las tres últimas respuestas completas sirven para entender preguntas de seguimiento
    const historial = turnos
      .filter((t) => t.estado === 'hecho')
      .slice(-3)
      .map((t) => ({ pregunta: t.reformulada ?? t.pregunta, respuesta: t.respuesta.slice(0, 600) }))
    const controlador = new AbortController()
    cancelar.current = controlador
    setPregunta('')
    setTurnos((ts) => [...ts, { id, pregunta: q, respuesta: '', fuentes: [], citadas: [], estado: 'buscando' }])
    try {
      await api.preguntar(q, historial, (tipo, datos) => {
        if (tipo === 'reformulada') actualizar(id, (t) => ({ ...t, reformulada: datos as string }))
        else if (tipo === 'progreso') actualizar(id, (t) => ({ ...t, progreso: datos as Turno['progreso'] }))
        else if (tipo === 'fuentes') actualizar(id, (t) => ({ ...t, fuentes: datos as Fuente[], estado: 'escribiendo' }))
        else if (tipo === 'texto') actualizar(id, (t) => ({ ...t, respuesta: t.respuesta + (datos as string) }))
        else if (tipo === 'fin') {
          const f = datos as { citadas: number[]; ms: number }
          actualizar(id, (t) => ({ ...t, citadas: f.citadas, ms: f.ms, estado: 'hecho' }))
        } else if (tipo === 'error') actualizar(id, (t) => ({ ...t, respuesta: datos as string, estado: 'error' }))
      }, controlador.signal)
      actualizar(id, (t) => (t.estado === 'buscando' || t.estado === 'escribiendo' ? { ...t, estado: 'hecho' } : t))
    } catch (e) {
      if (controlador.signal.aborted) {
        actualizar(id, (t) => ({ ...t, estado: 'detenido', citadas: citasEn(t.respuesta, t.fuentes.length) }))
      } else {
        actualizar(id, (t) => ({ ...t, respuesta: (e as Error).message, estado: 'error' }))
      }
    }
  }

  async function copiar(t: Turno) {
    try {
      await navigator.clipboard.writeText(paraCopiar(t))
      setCopiado(t.id)
      setTimeout(() => setCopiado(null), 1800)
    } catch {
      /* sin permiso de portapapeles: no hacemos nada */
    }
  }

  return (
    <section className="conversacion" aria-label="Conversación">
      <div className="hilo">
        {turnos.length === 0 ? (
          <div className="portada">
            <h1>¿Qué necesitas saber?</h1>
            <p>Pregunta como se lo preguntarías a un compañero. Faro busca en los documentos y vídeos de la empresa y te dice de dónde saca cada dato: la página o el minuto exacto.</p>
            {hayDocumentos && (
              <p className="biblioteca">
                Ahora mismo puede consultar <b>{numDocumentos} {numDocumentos === 1 ? 'documento o vídeo' : 'documentos y vídeos'}</b>,
                partidos en {numFragmentos.toLocaleString('es-ES')} fragmentos.
              </p>
            )}
            <div className="sugerencias">
              {SUGERENCIAS.map((s) => (
                <button key={s} type="button" onClick={() => void preguntar(s)} disabled={!hayDocumentos}>{s}</button>
              ))}
            </div>
          </div>
        ) : turnos.map((t) => (
          <article key={t.id} className="turno">
            <p className="pregunta">{t.pregunta}</p>
            {t.reformulada && <p className="entendido">Entendido como: {t.reformulada}</p>}
            <div className={'respuesta' + (t.estado === 'error' ? ' fallo' : '')} aria-live="polite">
              {t.estado === 'buscando' && !t.progreso && <p className="leyendo">Buscando en {numDocumentos} {numDocumentos === 1 ? 'fuente' : 'fuentes'}…</p>}
              {t.estado === 'buscando' && t.progreso && (
                <div className="leyendo-entero">
                  <p className="leyendo">
                    Leyendo «{titulo(t.progreso.documento)}» entero para resumirlo: parte {t.progreso.hecho + 1} de {t.progreso.total}…
                  </p>
                  <span className="progreso" role="progressbar" aria-label="Progreso del resumen" aria-valuemin={0}
                    aria-valuemax={t.progreso.total} aria-valuenow={t.progreso.hecho}>
                    <span style={{ width: `${Math.round((t.progreso.hecho / t.progreso.total) * 100)}%` }} />
                  </span>
                  <small>La próxima vez que lo pidas saldrá al momento.</small>
                </div>
              )}
              {t.estado === 'escribiendo' && !t.respuesta && t.fuentes.length > 0 && (
                <p className="leyendo">Leyendo {t.fuentes.length} pasajes de {nombres(t.fuentes)}…</p>
              )}
              {t.respuesta && (
                <TextoRespuesta texto={t.respuesta} numFuentes={t.fuentes.length}
                  citaActiva={citaActiva?.turno === t.id ? citaActiva.n : null} alCitar={(n) => alCitar(t, n)} />
              )}
              {t.estado === 'escribiendo' && t.respuesta && <span className="cursor" aria-hidden="true" />}
              {t.estado === 'detenido' && <p className="leyendo">Respuesta detenida.</p>}
            </div>
            {(t.estado === 'hecho' || t.estado === 'detenido') && t.fuentes.length > 0 && (
              <div className="usadas">
                <span>Consultado:</span>
                {(t.fuentes.length > 6 ? t.fuentes.filter((f) => t.citadas.includes(f.n)) : t.fuentes).map((f) => (
                  <button key={f.n} type="button" onClick={() => alCitar(t, f.n)}
                    className={'fuente-mini' + (t.citadas.includes(f.n) ? ' citada' : '')}
                    title={t.citadas.includes(f.n) ? 'Citado en la respuesta' : 'Consultado pero no citado'}>
                    <b>{f.n}</b> {titulo(f.documento)}{lugar(f) ? `, ${lugar(f)}` : ''}
                  </button>
                ))}
              </div>
            )}
            {(t.estado === 'hecho' || t.estado === 'detenido') && t.respuesta && (
              <div className="acciones-turno">
                <button type="button" className="enlace" onClick={() => void copiar(t)}>
                  {copiado === t.id ? 'Copiado con sus fuentes' : 'Copiar respuesta'}
                </button>
                {t.ms !== undefined && <span>Respondido en {(t.ms / 1000).toLocaleString('es-ES', { maximumFractionDigits: 1 })} s</span>}
              </div>
            )}
          </article>
        ))}
        <div ref={final} />
      </div>

      <form className="caja" onSubmit={(e) => { e.preventDefault(); void preguntar(pregunta) }}>
        <label htmlFor="pregunta" className="solo-lectores">Tu pregunta</label>
        <textarea id="pregunta" value={pregunta} rows={1} maxLength={500}
          placeholder={!hayDocumentos ? 'Primero sube algún documento' : turnos.length ? 'Pregunta otra cosa o sigue con el tema…' : 'Escribe tu pregunta…'}
          disabled={!hayDocumentos}
          onChange={(e) => setPregunta(e.target.value)}
          onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); void preguntar(pregunta) } }} />
        {ocupado ? (
          <button type="button" className="boton boton-parar" onClick={() => cancelar.current?.abort()}>Detener</button>
        ) : (
          <button type="submit" className="boton" disabled={!pregunta.trim()}>Preguntar</button>
        )}
      </form>
    </section>
  )
}

function citasEn(texto: string, numFuentes: number) {
  return [...new Set([...texto.matchAll(/\[(\d{1,2})\]/g)].map((m) => Number(m[1])))].filter((n) => n >= 1 && n <= numFuentes)
}
