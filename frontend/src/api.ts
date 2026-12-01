export interface Documento {
  id: string; nombre: string; tipo: 'pdf' | 'md' | 'txt' | 'video' | 'audio'; bytes: number; paginas: number | null
  fragmentos: number; subidoEn: string; demo: boolean
  /** Los vídeos y audios pasan por «transcribiendo» antes de estar listos */
  estado: 'listo' | 'transcribiendo' | 'error'; progreso: number | null; error: string | null; duracion: number | null
}
export interface Fuente {
  n: number; documentoId: string; documento: string; seccion: string | null; pagina: number | null
  /** Tramo citado en segundos, solo en vídeos y audios */
  inicio: number | null; fin: number | null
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
  /** Con XMLHttpRequest porque fetch no informa del progreso de subida (los vídeos tardan en subir). */
  subir: (archivo: File, alProgreso?: (fraccion: number) => void) => new Promise<Documento>((resolver, fallar) => {
    const datos = new FormData()
    datos.append('archivo', archivo)
    const xhr = new XMLHttpRequest()
    xhr.open('POST', '/api/documentos')
    xhr.responseType = 'json'
    xhr.upload.onprogress = (e) => { if (e.lengthComputable) alProgreso?.(e.loaded / e.total) }
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) resolver(xhr.response as Documento)
      else fallar(new Error((xhr.response as { detail?: string } | null)?.detail ?? `Error ${xhr.status}`))
    }
    xhr.onerror = () => fallar(new Error('No se pudo subir: se ha cortado la conexión con el servidor'))
    xhr.send(datos)
  }),
  reintentar: (id: string) => obtener<Documento>(`/api/documentos/${id}/reintentar`, { method: 'POST' }),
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

/** Dirección del archivo original; en un PDF abre la página citada y en un vídeo, el segundo citado. */
export const urlOriginal = (f: Pick<Fuente, 'documentoId' | 'pagina'> & { inicio?: number | null }) =>
  `/api/documentos/${f.documentoId}/original${f.pagina ? `#page=${f.pagina}` : f.inicio != null ? `#t=${Math.floor(f.inicio)}` : ''}`

export const urlTranscripcion = (documentoId: string) => `/api/documentos/${documentoId}/transcripcion`

const EXTENSIONES = /\.(md|markdown|txt|pdf|mp4|webm|mov|mkv|m4v|mp3|m4a|wav|ogg|opus|flac|aac)$/i

/** "Manual de acogida.md" → "Manual de acogida" */
export const titulo = (nombre: string) => nombre.replace(EXTENSIONES, '')

export const esAudio = (nombre: string) => /\.(mp3|m4a|wav|ogg|opus|flac|aac)$/i.test(nombre)

/** 754.2 → "12:34"; 3725 → "1:02:05" */
export function tiempo(segundos: number) {
  const s = Math.max(0, Math.floor(segundos))
  const h = Math.floor(s / 3600)
  const m = Math.floor((s % 3600) / 60)
  const r = String(s % 60).padStart(2, '0')
  return h ? `${h}:${String(m).padStart(2, '0')}:${r}` : `${m}:${r}`
}

export const lugar = (f: Pick<Fuente, 'seccion' | 'pagina'> & { inicio?: number | null; fin?: number | null }) =>
  [f.seccion, f.pagina ? `página ${f.pagina}` : null,
    f.inicio != null ? `minuto ${tiempo(f.inicio)}${f.fin != null ? `–${tiempo(f.fin)}` : ''}` : null]
    .filter(Boolean).join(', ')
