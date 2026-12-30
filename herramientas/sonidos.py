"""Los sonidos de Ethia (antes Kosmia), hechos desde cero (nada de bancos de sonidos): «cristal y agua».

Uso: python -I herramientas/sonidos.py            -> escribe app/src/main/res/raw/k_*.wav
     python -I herramientas/sonidos.py --muestra  -> además, herramientas/muestra_sonidos.wav con todos seguidos

Cada sonido es corto, suave y sin chasquidos (ataque y salida con rampa). 44,1 kHz, mono, 16 bits.
"""
import math
import pathlib
import random
import struct
import sys
import wave

TASA = 44100
RAIZ = pathlib.Path(__file__).resolve().parent.parent
SALIDA = RAIZ / "app" / "src" / "main" / "res" / "raw"
azar = random.Random(7)


def vacio(segundos: float) -> list[float]:
    return [0.0] * int(TASA * segundos)


def mezclar(base: list[float], otro: list[float], desde: float = 0.0, volumen: float = 1.0) -> list[float]:
    i0 = int(TASA * desde)
    if len(base) < i0 + len(otro):
        base = base + [0.0] * (i0 + len(otro) - len(base))
    for i, v in enumerate(otro):
        base[i0 + i] += v * volumen
    return base


def campana(f: float, dur: float, caida: float, parciales=((1.0, 1.0), (2.76, 0.28), (5.40, 0.08)),
            ataque: float = 0.004, desde_f: float | None = None, glide: float = 0.0) -> list[float]:
    """Una nota de cristal: senos con caída exponencial (los parciales altos caen antes)."""
    n = int(TASA * dur)
    out = []
    fases = [0.0] * len(parciales)
    for i in range(n):
        t = i / TASA
        fi = f if desde_f is None or glide <= 0 else f + (desde_f - f) * math.exp(-t / glide)
        env = min(1.0, t / ataque) * math.exp(-t / caida)
        v = 0.0
        for k, (mult, amp) in enumerate(parciales):
            fases[k] += 2 * math.pi * fi * mult / TASA
            v += amp * math.sin(fases[k]) * math.exp(-t * (mult - 1) * 2.2)
        out.append(v * env)
    return out


def ruido(dur: float, desde_corte: float, hasta_corte: float, forma=lambda x: math.sin(math.pi * x)) -> list[float]:
    """Soplo: ruido por un paso bajo que se abre o se cierra (un «fiu»)."""
    n = int(TASA * dur)
    out, y = [], 0.0
    for i in range(n):
        x = i / max(1, n - 1)
        corte = desde_corte * (hasta_corte / desde_corte) ** x
        a = 1 - math.exp(-2 * math.pi * corte / TASA)
        y += a * ((azar.random() * 2 - 1) - y)
        out.append(y * forma(x))
    return out


def rampa_final(s: list[float], ms: float = 12) -> list[float]:
    n = int(TASA * ms / 1000)
    for i in range(min(n, len(s))):
        s[-1 - i] *= i / n
    return s


def normalizar(s: list[float], pico: float) -> list[float]:
    m = max(1e-9, max(abs(v) for v in s))
    return [v / m * pico for v in s]


def guardar(nombre: str, s: list[float], pico: float) -> None:
    s = normalizar(rampa_final(s), pico)
    SALIDA.mkdir(parents=True, exist_ok=True)
    with wave.open(str(SALIDA / f"{nombre}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(TASA)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, v)) * 32767)) for v in s))
    TODOS.append((nombre, s))
    print(f"{nombre:14} {len(s) / TASA * 1000:5.0f} ms")


TODOS: list[tuple[str, list[float]]] = []

# toque: un tic de cristal, casi nada (botones, pestañas)
guardar("k_toque", mezclar(campana(1900, 0.06, 0.012, ((1.0, 1.0), (2.1, 0.2))), ruido(0.004, 6000, 9000), 0, 0.25), 0.32)

# marcar: una gota que cae en agua (baja de tono) y deja un brillo
gota = campana(840, 0.22, 0.07, ((1.0, 1.0), (2.4, 0.18)), desde_f=1320, glide=0.018)
brillo = campana(1318.5, 0.42, 0.16, ((1.0, 1.0), (2.76, 0.2)))
guardar("k_marcar", mezclar(gota, brillo, 0.035, 0.32), 0.62)

# desmarcar: la gota al revés, más bajita
guardar("k_desmarcar", campana(980, 0.16, 0.05, ((1.0, 1.0), (2.3, 0.12)), desde_f=640, glide=0.03), 0.42)

# día completo: arpegio de campanas Mi mayor (mi, sol#, si, mi) que se queda sonando
dia = vacio(1.7)
for k, f in enumerate((659.25, 830.61, 987.77, 1318.5)):
    dia = mezclar(dia, campana(f, 1.35, 0.55), 0.085 * k, 0.9 if k < 3 else 1.0)
dia = mezclar(dia, ruido(0.9, 5000, 9000, lambda x: (1 - x) ** 3 * min(1, x * 20)), 0.3, 0.05)
guardar("k_dia", dia, 0.7)

# racha: escala pentatónica que sube, con cola larga (hitos: 7, 30, 100 días…)
racha = vacio(2.3)
for k, f in enumerate((659.25, 739.99, 830.61, 987.77, 1108.73, 1318.5, 1661.2)):
    racha = mezclar(racha, campana(f, 1.5, 0.5 if k < 6 else 0.9), 0.07 * k, 0.75)
guardar("k_racha", racha, 0.7)

# abrir / cerrar una hoja: un soplo que se abre o se cierra
guardar("k_abrir", mezclar(ruido(0.24, 380, 2600), campana(523.25, 0.24, 0.09), 0.02, 0.06), 0.26)
guardar("k_cerrar", ruido(0.2, 2400, 420), 0.2)

# crear: un «pop» y dos notas que suben
crear = campana(1975.5, 0.05, 0.01, ((1.0, 1.0),))
crear = mezclar(crear, campana(987.77, 0.3, 0.09), 0.03, 0.8)
crear = mezclar(crear, campana(1318.5, 0.45, 0.16), 0.1, 0.9)
guardar("k_crear", crear, 0.6)

# error: dos notas graves suaves que bajan
error = mezclar(campana(329.63, 0.22, 0.08, ((1.0, 1.0), (2.0, 0.3))), campana(261.63, 0.32, 0.11, ((1.0, 1.0), (2.0, 0.3))), 0.12)
guardar("k_error", error, 0.5)

# deslizar: el tic que avisa de que al soltar se marca
guardar("k_deslizar", campana(1100, 0.05, 0.014, ((1.0, 1.0), (3.0, 0.1))), 0.34)

# tic: cada paso al mantener pulsado (+1, +1…)
guardar("k_tic", campana(2400, 0.025, 0.005, ((1.0, 1.0),)), 0.2)

if "--muestra" in sys.argv:
    muestra: list[float] = []
    for _, s in TODOS:
        muestra = muestra + s + vacio(0.35)
    with wave.open(str(RAIZ / "herramientas" / "muestra_sonidos.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(TASA)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, v)) * 32767)) for v in muestra))
    print("muestra:", RAIZ / "herramientas" / "muestra_sonidos.wav")
