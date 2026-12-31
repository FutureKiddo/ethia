<p align="center"><img src="docs/media/icono.png" width="112" alt="Ethia"></p>

<h1 align="center">Ethia</h1>

<p align="center"><b>Buenas costumbres, sin agobios.</b><br>Tus hábitos de cada día, con avisos a tu hora y rachas que aguantan un mal día. Para Android y Windows, gratis y libre.</p>

<p align="center">
  <a href="https://futurekiddo.github.io/ethia/"><b>La web</b></a> ·
  <a href="https://github.com/FutureKiddo/ethia/releases/latest"><b>Descargar para Android y Windows</b></a>
</p>

<p align="center">
  <img src="docs/media/01-hoy.webp" width="180" alt="Hoy: el anillo del día y tus hábitos de mañana, tarde y noche">
  <img src="docs/media/02-una-a-una.webp" width="180" alt="Una a una: un hábito cada vez, con sus rachas">
  <img src="docs/media/03-tu-dia.webp" width="180" alt="Tu día: tus hábitos ordenados por horas">
  <img src="docs/media/04-tu-semana.webp" width="180" alt="Tu semana: lo cumplido cada día y medio año de un vistazo">
</p>

<p align="center"><img src="docs/media/windows-hoy.webp" width="600" alt="Ethia en Windows: Hoy, tu día y tu semana a la vez"></p>

Antes se llamaba Kosmia. Su nombre viene de éthos (ἔθος), «costumbre».

## Qué hace

- Escribe «leer 20 min a las 22h» y el hábito se crea solo, con su aviso a esa hora.
- Marca lo que vas haciendo con un toque, también desde el aviso.
- **Una a una**, **Tu día** por horas, **Tu semana** y medio año de un vistazo.
- Si un día no puedes, un comodín guarda tu racha.
- Si llevabas tus hábitos en Glaux, te los traes en un momento.
- **En el PC (Windows):** Hoy, tu día y tu semana a la vez, clic derecho y atajos de teclado, avisos desde la bandeja y la misma casa que el móvil para tenerlo todo sincronizado.

## Con la familia Elysium

- **Elysium para Android** pone tus hábitos de hoy en un widget de la pantalla de inicio, y los marcas desde ahí.
- **Nemeus** marca solo «Ir al gym» al acabar el entreno, si las dos apps están en la misma casa.
- **Tu casa:** con un código, el móvil, la tablet y el PC llevan los mismos hábitos, sin crear ninguna cuenta.

## Tus datos

- Sin cuenta y sin anuncios. Tus hábitos y tu historial se guardan en tu móvil (o en tu PC).
- Solo si te unes a una casa se sincronizan por internet con tus otros aparatos, a través del servidor de esa casa.
- Ethia no se conecta a nada más: sin estadísticas y sin rastreo.

## Descargar

- **Android (APK)** y **Windows** (`Instalar Ethia.exe`): en [la última versión](https://github.com/FutureKiddo/ethia/releases/latest).
- **Tienda de Elysium:** en Elysium para Android o en Ágora, en el PC, busca Ethia y pulsa Instalar.
- **Si tenías Kosmia:** al abrir Ethia por primera vez se trae todos tus hábitos, tu historial y tus ajustes, y lo comprueba antes de cambiar nada. En Windows copia la carpeta de Kosmia sin tocarla.

## Desarrollo

App de Android en Kotlin con Jetpack Compose. La versión de Windows está en `pc/`: Compose para escritorio, con la misma lógica del móvil (`app/src/main/java/.../logica`), que compila desde ahí sin copiarla.

```bash
./gradlew testDebugUnitTest      # los tests
./gradlew assembleDebug          # una APK de pruebas
./gradlew assembleRelease -Ppuente=true   # la versión puente con el paquete de Kosmia
./gradlew -p pc run              # Ethia para Windows
./gradlew -p pc capturas         # sus capturas, sin abrir ventana (pc/build/capturas)
./gradlew -p pc createDistributable   # la carpeta con Ethia.exe y su Java
```

La APK firmada necesita una clave propia en `key.properties`, que no está en el repositorio. La versión puente se instala encima de Kosmia (`com.nocheconfy.kosmia`, la misma clave) y le pasa sus datos a Ethia (`com.nocheconfy.ethia`) por un `ContentProvider` que solo Ethia puede leer; el código está en `app/src/main/java/.../mudanza`.

## Licencia

Código abierto bajo la [GPL-3.0](LICENSE). Es parte de la familia Elysium: [Elysium](https://futurekiddo.github.io/elysium/), [Elysium para Android](https://futurekiddo.github.io/elysium-movil/), [Apolus](https://futurekiddo.github.io/apolus/), [Glaux](https://futurekiddo.github.io/glaux/), [Ethia](https://futurekiddo.github.io/ethia/), [Nemeus](https://futurekiddo.github.io/nemeus/), [Argeus](https://futurekiddo.github.io/argeus/) y [Graphis](https://futurekiddo.github.io/graphis/).

La imagen griega de la página web (carpeta `docs/`) es de Wikimedia Commons; su autor y su licencia salen al pie de la página.
