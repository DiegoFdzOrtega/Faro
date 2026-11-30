export interface Documento {
  id: string; nombre: string; tipo: 'pdf' | 'md' | 'txt'; bytes: number; paginas: number | null
  fragmentos: number; subidoEn: string; demo: boolean
}
export interface Fuente {
  n: number; documentoId: string; documento: string; seccion: string | null; pagina: number | null
  texto: string; similitud: number
}
export interface Estado { ollama: boolean; modeloChat: string; modeloEmbeddings: string; documentos: number; fragmentos: number }
export interface CasoPrueba { pregunta: string; documentoEsperado: string | null; palabrasClave: string[] }
export interface ResultadoCaso {
  n: number; pregunta: string; documentoEsperado: string | null; respuesta: string; documentosEncontrados: string[]
  recuperacion: boolean | null; citaCorrecta: boolean | null; correcta: boolean; faltan: string[]; ms: number
}
export interface ResumenEvaluacion {
  casos: number; aciertoGlobal: number; recuperacion: number; citasCorrectas: number; rechazosCorrectos: number; msMedio: number
}

async function error(res: Response) {
  try {
    const p = await res.json()
    return new Error(p?.detail ?? `Error ${res.status}`)
  } catch {
    return new Error(`Error ${res.status}`)
  }
}

async function obtener<T>(ruta: string, opciones?: RequestInit): Promise<T> {
  const res = await fetch(ruta, opciones)
  if (!res.ok) throw await error(res)
  return (res.status === 204 ? undefined : await res.json()) as T
}

/** Lee una respuesta Server-Sent Events y llama a alEvento con cada evento (datos en JSON). */
async function leerEventos(res: Response, alEvento: (tipo: string, datos: unknown) => void) {
  if (!res.ok || !res.body) throw await error(res)
  const lector = res.body.pipeThrough(new TextDecoderStream()).getReader()
  let resto = ''
  for (;;) {
    const { value, done } = await lector.read()
    if (done) break
    resto += value
    const bloques = resto.split(/\r?\n\r?\n/)
    resto = bloques.pop() ?? ''
    for (const bloque of bloques) {
      let tipo = 'message'
      const datos: string[] = []
      for (const linea of bloque.split(/\r?\n/)) {
        if (linea.startsWith('event:')) tipo = linea.slice(6).trim()
        else if (linea.startsWith('data:')) datos.push(linea.slice(5).replace(/^ /, ''))
      }
      if (datos.length) alEvento(tipo, JSON.parse(datos.join('\n')))
    }
  }
}

export const api = {
  estado: () => obtener<Estado>('/api/estado'),
  documentos: () => obtener<Documento[]>('/api/documentos'),
  subir: (archivo: File) => {
    const datos = new FormData()
    datos.append('archivo', archivo)
    return obtener<Documento>('/api/documentos', { method: 'POST', body: datos })
  },
  borrar: (id: string) => obtener<void>(`/api/documentos/${id}`, { method: 'DELETE' }),
  preguntasPrueba: () => obtener<CasoPrueba[]>('/api/evaluacion/preguntas'),

  async preguntar(
    pregunta: string,
    historial: { pregunta: string; respuesta: string }[],
    alEvento: (tipo: string, datos: unknown) => void,
    senal?: AbortSignal,
  ) {
    const res = await fetch('/api/preguntar', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
      body: JSON.stringify({ pregunta, historial }),
      signal: senal,
    })
    await leerEventos(res, alEvento)
  },

  async evaluar(alEvento: (tipo: string, datos: unknown) => void) {
    const res = await fetch('/api/evaluacion', { method: 'POST', headers: { Accept: 'text/event-stream' } })
    await leerEventos(res, alEvento)
  },
}

/** Dirección del archivo original; en un PDF, abre directamente la página citada. */
export const urlOriginal = (f: Pick<Fuente, 'documentoId' | 'pagina'>) =>
  `/api/documentos/${f.documentoId}/original${f.pagina ? `#page=${f.pagina}` : ''}`

/** "Manual de acogida.md" → "Manual de acogida" */
export const titulo = (nombre: string) => nombre.replace(/\.(md|markdown|txt|pdf)$/i, '')

export const lugar = (f: Pick<Fuente, 'seccion' | 'pagina'>) =>
  [f.seccion, f.pagina ? `página ${f.pagina}` : null].filter(Boolean).join(', ')
