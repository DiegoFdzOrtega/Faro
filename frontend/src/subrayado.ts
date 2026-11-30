/**
 * Subrayado inteligente: de todo el fragmento citado, marca solo las frases
 * que comparten más palabras con la respuesta (y la pregunta).
 */

const VACIAS = new Set((
  'para como pero porque cuando donde desde hasta entre sobre tras ante bajo segun durante mediante ' +
  'este esta estos estas ese esa esos esas aquel aquella esto eso todo toda todos todas otro otra otros otras ' +
  'cual cuales quien quienes cuanto cuanta cuantos cuantas mucho mucha muchos muchas poco poca pocos pocas ' +
  'tiene tienen tener haber habra hace hacen puede pueden debe deben sera seran esta estan estar ' +
  'tambien solo siempre nunca ademas cada mismo misma mismos mismas muy mas menos algo nada ' +
  'segun sido sera fueron sean siendo hay ello ellos ellas usted ustedes nuestro nuestra vuestro ' +
  'dias dia caso casos forma parte segun respuesta pregunta documento documentos'
).split(' '))

const normalizar = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()

export function palabras(texto: string): Set<string> {
  return new Set(
    normalizar(texto)
      .replace(/\[\d{1,2}\]/g, ' ')
      .split(/[^a-z0-9ñ]+/)
      .filter((p) => (p.length > 3 || /^\d+$/.test(p)) && !VACIAS.has(p)),
  )
}

export interface Trozo { texto: string; marcado: boolean }

/** Divide en frases y decide cuáles se subrayan. Si ninguna destaca, se subraya todo. */
export function subrayar(fragmento: string, respuesta: string, pregunta: string): Trozo[][] {
  const clave = palabras(respuesta + ' ' + pregunta)
  const parrafos = fragmento.split(/\n{2,}/).map((p) => p.match(/[^.!?;:]+[.!?;:]*\s*/g) ?? [p])
  const puntuar = (frase: string) => [...palabras(frase)].filter((p) => clave.has(p)).length
  const maximo = Math.max(0, ...parrafos.flat().map(puntuar))
  const umbral = Math.max(2, Math.ceil(maximo * 0.5))
  return parrafos.map((frases) =>
    frases.map((texto) => ({ texto, marcado: maximo < 2 ? true : puntuar(texto) >= umbral })),
  )
}
