import type { ReactNode } from 'react'

/**
 * Pinta la respuesta de la IA: párrafos, listas, **negritas** y las citas [n]
 * convertidas en marcas de subrayador que se pueden pulsar.
 */
export function TextoRespuesta({ texto, numFuentes, citaActiva, alCitar }: {
  texto: string
  numFuentes: number
  citaActiva: number | null
  alCitar: (n: number) => void
}) {
  const enLinea = (linea: string, clave: string): ReactNode[] =>
    linea.split(/(\*\*[^*]+\*\*|\[\d{1,2}\])/g).filter(Boolean).map((trozo, i) => {
      const cita = trozo.match(/^\[(\d{1,2})\]$/)
      if (cita) {
        const n = Number(cita[1])
        if (n < 1 || n > numFuentes) return null
        return (
          <button key={`${clave}-${i}`} type="button" className={'cita' + (citaActiva === n ? ' activa' : '')}
            onClick={() => alCitar(n)} aria-label={`Ver fuente ${n}`}>{n}</button>
        )
      }
      if (trozo.startsWith('**') && trozo.endsWith('**')) return <strong key={`${clave}-${i}`}>{trozo.slice(2, -2)}</strong>
      return <span key={`${clave}-${i}`}>{trozo}</span>
    })

  const bloques: ReactNode[] = []
  let lista: ReactNode[] = []
  const cerrarLista = () => {
    if (lista.length) bloques.push(<ul key={`l${bloques.length}`}>{lista}</ul>)
    lista = []
  }
  texto.split('\n').forEach((linea, i) => {
    const item = linea.match(/^\s*(?:[-*•]|\d+[.)])\s+(.*)$/)
    if (item) {
      lista.push(<li key={i}>{enLinea(item[1], `i${i}`)}</li>)
    } else if (linea.trim()) {
      cerrarLista()
      bloques.push(<p key={i}>{enLinea(linea, `p${i}`)}</p>)
    }
  })
  cerrarLista()
  return <>{bloques}</>
}
