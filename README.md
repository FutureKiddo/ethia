# Kosmia

**Buenas costumbres, sin agobios.** Tus hábitos de cada día, con avisos a tu hora y rachas que aguantan un mal día.

Página: https://futurekiddo.github.io/kosmia/

![Kosmia](docs/media/01-hoy.webp)

## Qué hace

- Escribe «leer 20 min a las 22h» y el hábito se crea solo, con su aviso a esa hora.
- Marca lo que vas haciendo con un toque, también desde el aviso.
- **Una a una**, **Tu día** por horas, **Tu semana** y medio año de un vistazo.
- Si un día no puedes, un comodín guarda tu racha.
- Si llevabas tus hábitos en Glaux, te los traes en un momento.
- **En el PC (Windows):** Hoy, tu día y tu semana a la vez, clic derecho y atajos de teclado, avisos desde la bandeja y la misma casa que el móvil para tenerlo todo sincronizado.

## Descargar

- **Android (APK)** y **Windows** (`Instalar Kosmia.exe`): en [la última versión](https://github.com/FutureKiddo/kosmia/releases/latest).
- **Tienda de Elysium:** en Elysium para Android o en Ágora, en el PC, busca Kosmia y pulsa Instalar.

## Desarrollo

App de Android en Kotlin con Jetpack Compose. La versión de Windows está en `pc/`: Compose para escritorio, con la misma lógica del móvil (`app/src/main/java/.../logica`), que compila desde ahí sin copiarla.

```bash
./gradlew testDebugUnitTest      # los tests
./gradlew assembleDebug          # una APK de pruebas
./gradlew -p pc run              # Kosmia para Windows
./gradlew -p pc capturas         # sus capturas, sin abrir ventana (pc/build/capturas)
./gradlew -p pc createDistributable   # la carpeta con Kosmia.exe y su Java
```

La APK firmada necesita una clave propia en `key.properties`, que no está en el repositorio.

## Licencia

Código abierto bajo la [GPL-3.0](LICENSE). Es parte de la familia Elysium: [Elysium](https://futurekiddo.github.io/elysium/), [Elysium para Android](https://futurekiddo.github.io/elysium-movil/), [Apolus](https://futurekiddo.github.io/apolus/), [Glaux](https://futurekiddo.github.io/glaux/), [Kosmia](https://futurekiddo.github.io/kosmia/), [Nemeus](https://futurekiddo.github.io/nemeus/) e [Iridia](https://futurekiddo.github.io/iridia/).

Las imágenes griegas de la página web (carpeta `docs/`) son de Wikimedia Commons y del Metropolitan Museum of Art; su autor y su licencia salen al pie de la página.
