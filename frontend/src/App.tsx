import { useCallback, useEffect, useState } from 'react'
import { api, type Documento, type Estado, type Fuente } from './api'
import { Conversacion, type Turno } from './Conversacion'
import { Estanteria } from './Estanteria'
import { Evaluacion } from './Evaluacion'
import { Hoja } from './Hoja'

type Vista = 'preguntar' | 'examen'
type Tema = 'dia' | 'noche'

function temaInicial(): Tema {
  try {
    const guardado = localStorage.getItem('faro-tema')
    if (guardado === 'dia' || guardado === 'noche') return guardado
  } catch {
    /* sin almacenamiento */
  }
  return window.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'noche' : 'dia'
}

export default function App() {
  const [vista, setVista] = useState<Vista>('preguntar')
  const [tema, setTema] = useState<Tema>(temaInicial)
  const [documentos, setDocumentos] = useState<Documento[]>([])
  const [estado, setEstado] = useState<Estado | null>(null)
  const [sinConexion, setSinConexion] = useState(false)
  const [fuente, setFuente] = useState<Fuente | null>(null)
  const [turnoCitado, setTurnoCitado] = useState<Turno | null>(null)
  const [cita, setCita] = useState<{ turno: number; n: number } | null>(null)

  const recargar = useCallback(() => {
    api.documentos().then((d) => { setDocumentos(d); setSinConexion(false) }).catch(() => setSinConexion(true))
    api.estado().then(setEstado).catch(() => setEstado(null))
  }, [])

  useEffect(() => {
    recargar()
    const t = setInterval(() => api.estado().then(setEstado).catch(() => setEstado(null)), 15000)
    return () => clearInterval(t)
  }, [recargar])

  // Mientras haya vídeos transcribiéndose, se consulta el progreso cada 2 segundos
  const transcribiendo = documentos.some((d) => d.estado === 'transcribiendo')
  useEffect(() => {
    if (!transcribiendo) return
    const t = setInterval(recargar, 2000)
    return () => clearInterval(t)
  }, [transcribiendo, recargar])

  // Solo cuentan los que ya se pueden consultar
  const listos = documentos.filter((d) => d.estado === 'listo')

  useEffect(() => {
    document.documentElement.dataset.tema = tema
    try {
      localStorage.setItem('faro-tema', tema)
    } catch {
      /* sin almacenamiento */
    }
  }, [tema])

  function verCita(turno: Turno, n: number) {
    setFuente(turno.fuentes.find((f) => f.n === n) ?? null)
    setTurnoCitado(turno)
    setCita({ turno: turno.id, n })
  }

  return (
    <div className="app">
      <header className="barra">
        <a className="marca" href="#" onClick={(e) => { e.preventDefault(); setVista('preguntar') }}>
          <svg width="26" height="26" viewBox="0 0 32 32" aria-hidden="true">
            <path d="M13 27h6l-1.2-13h-3.6z" fill="currentColor" />
            <path d="M12.5 14h7l-1-3h-5z" fill="#2D5B6B" />
            <path d="M16 11 4 6v4zM16 11l12-5v4z" fill="#F2C230" />
          </svg>
          <span>Faro</span>
        </a>
        <nav aria-label="Secciones">
          <button type="button" className={vista === 'preguntar' ? 'activa' : ''} aria-current={vista === 'preguntar'} onClick={() => setVista('preguntar')}>Preguntar</button>
          <button type="button" className={vista === 'examen' ? 'activa' : ''} aria-current={vista === 'examen'} onClick={() => setVista('examen')}>Calidad</button>
        </nav>
        <button type="button" className="tema" onClick={() => setTema(tema === 'noche' ? 'dia' : 'noche')}
          aria-label={tema === 'noche' ? 'Cambiar a modo día' : 'Cambiar a modo noche'}>
          {tema === 'noche' ? (
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
              <circle cx="12" cy="12" r="4" /><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
            </svg>
          ) : (
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z" />
            </svg>
          )}
          {tema === 'noche' ? 'Modo día' : 'Modo noche'}
        </button>
        <p className={'estado' + (estado?.ollama ? ' en-linea' : '')} title={estado ? `Chat: ${estado.modeloChat}. Búsqueda: ${estado.modeloEmbeddings}` : ''}>
          {sinConexion ? 'Sin conexión con el servidor'
            : !estado ? 'Conectando…'
            : estado.ollama ? `IA local con ${estado.modeloChat}, sin enviar datos fuera` : 'Ollama no está abierto'}
        </p>
      </header>

      {sinConexion && (
        <p className="aviso-error banda">No se puede hablar con el servidor de Faro. Arranca el backend (<code>maven.bat spring-boot:run</code>) y recarga.</p>
      )}

      {vista === 'preguntar' ? (
        <main className="mesa-trabajo">
          <Estanteria documentos={documentos} alCambiar={recargar} />
          <Conversacion numDocumentos={listos.length} numFragmentos={listos.reduce((s, d) => s + d.fragmentos, 0)}
            citaActiva={cita} alCitar={verCita} />
          <Hoja fuente={fuente} respuesta={turnoCitado?.respuesta ?? ''} pregunta={turnoCitado?.reformulada ?? turnoCitado?.pregunta ?? ''}
            alCerrar={() => { setFuente(null); setCita(null) }} />
        </main>
      ) : (
        <main className="pagina-examen">
          <Evaluacion hayDocumentos={listos.length > 0} />
        </main>
      )}
    </div>
  )
}
