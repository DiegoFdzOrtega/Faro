import { useEffect, useState } from 'react'
import { api, titulo, type CasoPrueba, type ResultadoCaso, type ResumenEvaluacion } from './api'

const Marca = ({ valor }: { valor: boolean | null }) =>
  valor === null ? <span className="tenue">—</span>
    : <span className={valor ? 'si' : 'no'}>{valor ? 'Sí' : 'No'}</span>

export function Evaluacion({ hayDocumentos }: { hayDocumentos: boolean }) {
  const [casos, setCasos] = useState<CasoPrueba[]>([])
  const [resultados, setResultados] = useState<ResultadoCaso[]>([])
  const [resumen, setResumen] = useState<ResumenEvaluacion | null>(null)
  const [enMarcha, setEnMarcha] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    api.preguntasPrueba().then(setCasos).catch((e: Error) => setError(e.message))
  }, [])

  async function pasar() {
    setResultados([])
    setResumen(null)
    setError(null)
    setEnMarcha(true)
    try {
      await api.evaluar((tipo, datos) => {
        if (tipo === 'caso') setResultados((r) => [...r, datos as ResultadoCaso])
        if (tipo === 'resumen') setResumen(datos as ResumenEvaluacion)
      })
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setEnMarcha(false)
    }
  }

  const metricas = resumen ? [
    { valor: resumen.aciertoGlobal, texto: 'respuestas correctas' },
    { valor: resumen.recuperacion, texto: 'veces encuentra el documento correcto' },
    { valor: resumen.citasCorrectas, texto: 'veces cita el documento correcto' },
    { valor: resumen.rechazosCorrectos, texto: 'veces admite que no lo sabe cuando no está en los documentos' },
  ] : []

  return (
    <section className="evaluacion">
      <header className="eval-cabeza">
        <div>
          <h1>¿Cuánto se puede fiar uno de Faro?</h1>
          <p>
            Un examen de {casos.length || 12} preguntas con respuesta conocida. Dos de ellas no están en ningún documento:
            la respuesta buena es reconocer que no lo sabe, no inventárselo.
          </p>
        </div>
        <button type="button" className="boton" onClick={pasar} disabled={enMarcha || !hayDocumentos}>
          {enMarcha ? `Corrigiendo ${resultados.length + 1} de ${casos.length}…` : resultados.length ? 'Repetir el examen' : 'Pasar el examen'}
        </button>
      </header>
      {error && <p className="aviso-error" role="alert">{error}</p>}

      {metricas.length > 0 && (
        <dl className="notas">
          {metricas.map((m) => (
            <div key={m.texto} className={m.valor >= 80 ? 'nota bien' : m.valor >= 60 ? 'nota regular' : 'nota mal'}>
              <dt>{m.texto}</dt>
              <dd>{m.valor} %</dd>
            </div>
          ))}
          <div className="nota">
            <dt>de media por respuesta, con IA local</dt>
            <dd>{(resumen!.msMedio / 1000).toLocaleString('es-ES', { maximumFractionDigits: 1 })} s</dd>
          </div>
        </dl>
      )}

      <div className="tabla-envoltorio">
        <table className="tabla-eval">
          <thead>
            <tr><th>Pregunta</th><th>Debería salir de</th><th>Lo encuentra</th><th>Cita bien</th><th>Correcta</th></tr>
          </thead>
          <tbody>
            {(resultados.length ? resultados : []).map((r) => (
              <tr key={r.n}>
                <td>
                  <strong>{r.pregunta}</strong>
                  <details>
                    <summary>Ver respuesta</summary>
                    <p>{r.respuesta}</p>
                    {r.faltan.length > 0 && <p className="tenue">Le faltaba: {r.faltan.join(', ')}</p>}
                  </details>
                </td>
                <td>{r.documentoEsperado ? titulo(r.documentoEsperado) : <em>Ninguno (debe decir que no lo sabe)</em>}</td>
                <td><Marca valor={r.recuperacion} /></td>
                <td><Marca valor={r.citaCorrecta} /></td>
                <td><Marca valor={r.correcta} /></td>
              </tr>
            ))}
            {resultados.length === 0 && casos.map((c) => (
              <tr key={c.pregunta} className="pendiente">
                <td>{c.pregunta}</td>
                <td>{c.documentoEsperado ? titulo(c.documentoEsperado) : <em>Ninguno (debe decir que no lo sabe)</em>}</td>
                <td colSpan={3} className="tenue">Sin pasar</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}
