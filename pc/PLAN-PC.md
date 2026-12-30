# Ethia para Windows: el plan

> Este plan se escribió cuando la app aún se llamaba Kosmia: donde pone Kosmia, hoy es Ethia (paquete `com.nocheconfy.ethia`, código en `pc/src/main/kotlin/com/nocheconfy/ethia/pc`, datos en `%APPDATA%\Noche Confy\Ethia`). Las claves de la casa (`kosmia.habitos`, `kosmia.libro.<aparato>` y el tipo `kosmia`) no han cambiado.

Versión de PC de Kosmia, con cada pantalla rediseñada para ordenador. Las mismas cuentas y los mismos hábitos que en el móvil.

## 1. Cómo se monta (sin tocar el móvil)

- **Una compilación aparte** en `kosmia\pc` (con su propio `settings.gradle.kts`). La del móvil no cambia. Lo único que se ha movido en el móvil es `object Colores`, que pasa de `Tema.kt` a `Colores.kt` (en el mismo paquete, así que para Android no cambia nada). Se comprobará con los tests del móvil en el próximo turno de compilar.
- **El código común no se copia.** El PC compila directamente desde `app/src/main/java`:
  - `logica/`: hábitos, rachas, progreso, Sincro, TextoNatural y EventosEco;
  - `ui/Calculos.kt` (Textos y Calculos) y `ui/Demo.kt`;
  - `ui/tema/Iconos.kt` y `ui/tema/Colores.kt`.

  Las fuentes son las mismas de `res/font`. Si algún día se quiere, todo esto se puede mover a `kosmia/comun/` como en Apolus, y el efecto es el mismo.
- **Lo propio del PC** va en `pc/src/main/kotlin/com/nocheconfy/kosmia/pc`: la ventana, las páginas, el teclado, la bandeja, los avisos y el guardado.
- Usa Kotlin 2.4.0, Compose Multiplatform 1.11.1 y JDK 17, lo mismo que Apolus para el PC (ya está todo en el PC).

## 2. Dónde se guarda

En `%APPDATA%\Noche Confy\Kosmia\libro.json`, con `Sincro.aJson`/`deJson`, en el mismo formato que las copias del móvil. Se escribe en un archivo temporal que luego se renombra (así nunca queda a medias) y se guarda también la copia de ayer.

## 3. Sincronizar: la casa (recomendado)

El PC es **un aparato más de Kosmia** en la casa (Supabase «eco»):

- **Sin cuentas nuevas.** Se une con el código de la casa, como el móvil (Ajustes › Tu casa), con sesión anónima.
- **Usa lo que ya existe.** Cada Kosmia publica `kosmia.libro.<aparato>` y lee las de los demás. Luego se juntan con `Sincro.fusionar`: gana el cambio más nuevo, y los borrados viajan como lápidas. Es el mismo sistema que ya junta el móvil con la tablet, así que no hace falta SQL nuevo ni tocar Supabase.
- **Funciona fuera de casa** (en el instituto, por ejemplo) y aunque el móvil esté apagado.
- **Cuándo sincroniza:** al abrir, cada 5 minutos con la ventana abierta y cada 15 si está en la bandeja.
- **Ágora (Elysium PC) sigue igual:** lee `kosmia.habitos` y manda los «hecho» a `kosmia`. Con dos Kosmias en la casa, el que coge un evento lo marca como hecho (`eco_hecho`) y el PC no aplica eventos ya hechos. Así una suma de Ágora o del Stream Deck no se cuenta dos veces.
- **Descartado: Wi-Fi de casa** (móvil y PC hablando directamente). Solo funciona en casa y con los dos encendidos, hay que emparejarlos y pelearse con el cortafuegos (Apolus ya tuvo ese problema en el instituto).

## 4. Las pantallas

- **Barra a la izquierda** (nunca abajo):
  - arriba, Kosmia y la fecha;
  - en medio, Hoy, Tu día (solo cuando no cabe dentro de Hoy), Una a una, Tus hábitos y Semana y año, cada una con su dato vivo (5/8, quedan 3, 70 %);
  - abajo, «Lo siguiente» con su botón, y tu casa con Ajustes.

  Con la ventana estrecha (menos de 1000 px) la barra se queda en iconos.
- **Hoy.** Con la ventana ancha (1360 px o más) hay tres columnas:
  - la lista del día, como en el móvil, con el cuadro de escribir;
  - tu día por horas, con la raya de «Ahora» y lo siguiente en Egeo;
  - tu semana: datos, rejilla y rachas.

  Con la ventana media se ven las dos primeras columnas, y con la estrecha, solo la lista.
- **Una a una.** La carta en grande con sus botones y sus teclas, y a la derecha la fila de lo que queda.
- **Tus hábitos.** Una tabla (cuándo, racha, últimos 30 días) con la ficha del elegido al lado: su porqué, sus números, 18 semanas día a día y los botones Cambiar y Archivar. Se puede filtrar por momento del día.
- **Semana y año.**
  - Arriba, cuatro datos.
  - Debajo, la semana de cada hábito en grande, con lo que llevaste dentro de cada cuadro (6/8, 35′), y al lado tus mejores días en barras.
  - Abajo, medio año a lo ancho.

  Con ← y → se cambia de semana.
- **Ajustes.**
  - Tu casa, con sus aparatos.
  - Copias: se arrastra un archivo de Kosmia o de Glaux a la ventana.
  - Windows: avisos, abrir con Windows, la bandeja y los sonidos.
  - La chuleta de atajos.
- **Crear o cambiar un hábito:** una hoja que sale por la derecha (en el móvil sale por abajo). Falta diseñarla.

## 5. Ratón y teclado

- **Clic derecho** en cualquier hábito: Hecho hoy, Sumar, Recordármelo en 30 min, Ver su ficha, Cambiar, Archivar y Borrar.
- **Al pasar el ratón**, la fila se aclara y enseña su atajo, y la barra enseña Ctrl + su número.
- **Atajos de teclado:**

  | Atajo | Qué hace |
  |---|---|
  | Ctrl+N | Escribir un hábito nuevo |
  | ↑ ↓ | Elegir un hábito |
  | Espacio | Hecho |
  | + − | Sumar o quitar |
  | Intro | Abrir su ficha |
  | Alt+← | Ver ayer |
  | Ctrl+1–5 | Ir a cada página |
  | Ctrl+, | Ajustes |
  | Esc | Volver |
  | F2 | Cambiar |
  | Supr | Borrar |
  | Ctrl+O / Ctrl+S | Traer y guardar copias |
  | F5 | Sincronizar |

- **La ventana** se puede redimensionar (mínimo 760×560) y lleva la barra de título negra de Windows 11.

## 6. Avisos y bandeja

- Un icono junto al reloj.
- Avisos de Windows a la hora de cada hábito, con los botones «Hecho» y «Luego», como en el móvil.
- Opcional, en Ajustes: abrir con Windows, escondida.

## 7. Instalador y tienda

- **El instalador:** `Instalar-Kosmia-Windows.exe`, hecho con jpackage desde Compose. Se instala por usuario, sin pedir administrador, y pone accesos en el menú Inicio y en el escritorio. El icono `.ico` sale del meandro.
- **La tienda:** el apartado `"windows"` en `tienda-nueva\kosmia\ficha.json`, las capturas `windows-01…05` de 1600×1000 en `tienda-nueva\kosmia\capturas` y `capturas.txt`.
- Publicar, solo con el OK del dueño.

## 8. Pasos

1. **Ahora:** el prototipo con datos inventados y las capturas de prueba, para aprobarlas.
2. **Con su OK:** el guardado, el teclado completo, la hoja de crear o cambiar y el clic derecho de verdad.
3. La casa (sincronizar), los avisos y la bandeja.
4. El instalador, y la ficha y las capturas de la tienda.
5. Las pruebas. Las de `logica` ya pasan en el móvil; las del PC se harán con ImageComposeScene, como las capturas.
