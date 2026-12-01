"""
Transcribe un vídeo o audio con Whisper (faster-whisper), en local.

Faro lo lanza por debajo; no hace falta usarlo a mano. Escribe una línea JSON por evento:
  {"tipo": "info", "duracion": 754.2, "idioma": "es"}
  {"tipo": "segmento", "inicio": 12.5, "fin": 16.1, "texto": "..."}
  {"tipo": "fin"}
  {"tipo": "error", "mensaje": "..."}

faster-whisper trae su propio decodificador (PyAV), así que no hace falta instalar ffmpeg.
El modelo se descarga solo la primera vez.
"""
import argparse
import json
import sys


def emitir(**evento):
    print(json.dumps(evento, ensure_ascii=False), flush=True)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    p = argparse.ArgumentParser()
    p.add_argument("archivo")
    p.add_argument("--modelo", default="small")
    p.add_argument("--idioma", default="es")
    p.add_argument("--dispositivo", default="cpu")
    a = p.parse_args()

    try:
        from faster_whisper import WhisperModel
    except ImportError:
        emitir(tipo="error", mensaje="Falta faster-whisper. Instálalo con: pip install faster-whisper")
        sys.exit(2)

    try:
        # int8 en CPU es rápido y gasta poca memoria; en una gráfica NVIDIA, float16
        tipo_calculo = {"cpu": "int8", "cuda": "float16"}.get(a.dispositivo, "auto")
        modelo = WhisperModel(a.modelo, device=a.dispositivo, compute_type=tipo_calculo)
        segmentos, info = modelo.transcribe(
            a.archivo,
            language=a.idioma or None,
            vad_filter=True,          # se salta los silencios: más rápido y sin frases inventadas
            beam_size=5,
        )
        emitir(tipo="info", duracion=round(info.duration, 2), idioma=info.language)
        for s in segmentos:
            texto = s.text.strip()
            if texto:
                emitir(tipo="segmento", inicio=round(s.start, 2), fin=round(s.end, 2), texto=texto)
        emitir(tipo="fin")
    except Exception as e:  # noqa: BLE001 - el mensaje llega a la web tal cual
        emitir(tipo="error", mensaje=f"{type(e).__name__}: {e}")
        sys.exit(1)


if __name__ == "__main__":
    main()
