# Plan de migración de Notable a Jetpack Compose

Objetivo: pasar las pantallas de XML a Jetpack Compose sin cambiar el comportamiento. Cada fase deja la app compilando y en verde en CI. Las pantallas se migran de una en una.

Estado: fases 0 a 5 completas en la rama `compose-migration`. Falta la prueba manual en un dispositivo (ver `docs/manual-test-checklist.md` y `docs/compose-migration-report.md`).

Estado de partida (rama `modernize`, commit `463a42c`):

- Kotlin 1.9.24, AGP 8.5.2, Gradle 8.7, `compileSdk`/`targetSdk` 36, `minSdk` 14.
- 20 archivos `.kt`, 0 `.java`. Sin Jetpack Compose.
- 4 pantallas con XML: `DetailActivity`, `MainActivity`, `HistoryActivity` y `PreferencesActivity` (esta última usa `MaterialPreferenceLibrary`).
- Datos en SQLite propio (`NotificationDataSource`). Sin pruebas automáticas.
- CI: `android.yml` (APK debug) y `checks.yml` (`assembleDebug` y `lintDebug`).

Reglas para todas las fases:

1. Una fase = uno o dos commits pequeños, con un solo tema.
2. Mantener el comportamiento: mismos textos, mismos datos, mismas claves de preferencias, mismas acciones.
3. La apariencia sigue el tema actual (colores, tema oscuro, colores dinámicos de Android 12+ y fondo de diálogo).
4. El nombre de cada clase de pantalla no cambia, así el manifest no cambia.
5. Probar a mano cada pantalla migrada antes de borrar su XML.
6. No borrar un layout ni una librería hasta que su última pantalla esté migrada.

---

## Fase 0. Preparación del build (sin cambios de pantalla) — hecha

**Paso 0.1 — Rama y base**
- Crear la rama `compose-migration` desde `modernize`.
- CI en verde antes de tocar nada.

**Paso 0.2 — Subir `minSdk` de 14 a 21**
- Jetpack Compose exige `minSdk` 21 como mínimo.
- Cambiar `minSdkVersion 14` a 21 en `notableLibrary/build.gradle` y `notablePro/build.gradle`.
- Efecto: la app deja de instalarse en Android 4.x y 5.0. En Android 5.1 o más nuevo no cambia nada.
- Verificación: build, lint y CI en verde.

**Paso 0.3 — Añadir Compose al módulo de librería**
- `buildFeatures { compose true }` y `composeOptions { kotlinCompilerExtensionVersion '1.5.14' }` (compatible con Kotlin 1.9.24).
- Dependencias: BOM de Compose `2024.06.00`, `ui`, `foundation`, `material3` y `activity-compose`.
- No se toca ninguna pantalla todavía.
- Verificación: build, lint y CI en verde.

---

## Fase 1. `DetailActivity` (la pantalla más sencilla) — hecha

Es la pantalla con menos estado: un texto, la hora de la alarma y tres botones.

**Paso 1.1 — Pantalla en Compose**
- Crear `DetailScreen.kt` con `TopAppBar`, texto con enlaces y copiado al pulsar largo, hora de alarma y los tres botones (cerrar, editar, hecho).
- Adaptar el menú: historial como icono si la preferencia está activa; en el menú desplegable, fijar/quitar fijado y ajustes.
- Mantener el snackbar de "Deshecho" al pulsar Hecho, con el mismo tiempo y el mismo deshacer.
- Mantener el tema de diálogo (`TransAppTheme` / `TransDarkAppTheme`), el tema oscuro y los colores dinámicos.
- `DetailActivity` conserva su nombre y su base `FragmentActivity`; solo cambia el contenido a `setContent`.
- Verificación: build, lint y CI. Prueba manual: abrir desde una notificación, enlace, copiar texto, fijar, editar, hecho + deshacer, menú historial.

**Paso 1.2 — Borrar el layout viejo**
- Borrar `res/layout/activity_confirm.xml` cuando la prueba manual pase.
- Revisión: sin cambios de lógica.

---

## Fase 2. `MainActivity` (pantalla de alta) — hecha

- Pantalla Compose: barra con menú (historial), selector de color con los 4 iconos y su estado seleccionado, campo de texto multilínea, botón de voz, botón de añadir que se activa al escribir, long-press para guardar sin cerrar.
- Mantener: textos y pistas actuales, guardar al compartir (`ACTION_SEND`), teclado automático, permiso de notificaciones en Android 13+ con su diálogo, y la extensión de la variante Pro.
- El fondo y el estilo de ventana de diálogo siguen igual.
- Borrar `activity_main.xml` al terminar las pruebas manuales.

---

## Fase 3. `HistoryActivity` (historial) — hecha

- Barra Compose con menú: agrupar por color (con marca) y borrar historial (visible si hay descartados).
- Campo de búsqueda, lista con el mismo orden y filtro, vista vacía con los mismos textos.
- Deslizar solo los descartados para borrar, con snackbar de deshacer; botón Restaurar en cada fila; confirmación al borrar historial.
- Mantener la posición al girar y el padding de las barras del sistema en Android 15+.
- Convertir el adaptador de `Cursor` a lista de `NotificationItem` sin cambiar el orden ni el filtro de la consulta.
- Borrar `activity_history.xml`, `content_history.xml`, `row_notification_item.xml`, `NotificationAdapter` y `CursorRecyclerViewAdapter` cuando ya no se usen.

---

## Fase 4. `PreferencesActivity` (ajustes) — hecha

Es la más delicada porque usa `MaterialPreferenceLibrary` con preferencias XML.

**Paso 4.1 — Pantalla Compose de ajustes**
- Mantener exactamente las mismas claves: `dark_theme`, `shortcut`, `expand_buttons`, `priority`, `onClickAction`, `show_on_lock_screen`, `swipe`, `enable_history`, `save_on_long_click`, `notification_sound`, `app_language`.
- Mantener las acciones de exportar e importar copia de seguridad (selector de archivo y copia en hilo de fondo) y el idioma de la app en Android 13+.
- Mantener la reconstrucción de notificaciones al salir (`onPause`).
- Resolver las limitaciones de Android antiguo como ahora (por ejemplo, opciones desactivadas según versión).

**Paso 4.2 — Quitar la librería vieja**
- Quitar `MaterialPreferenceLibrary` y `xml_preferences.xml` cuando la pantalla nueva esté probada.

---

## Fase 5. Limpieza y verificación final — hecha

- Quitar layouts XML y recursos que ya no se usen.
- Revisar `proguard-rules.txt`: las reglas de `onClick` por XML dejan de hacer falta cuando no queden vistas XML; la regla del modelo y las de librerías se mantienen.
- Revisar dependencias de vistas que dejen de usarse (`coordinatorlayout`, etc.) y actualizar el plan y el informe de migración.
- Pasar la lista de pruebas manuales completa en un dispositivo o emulador con Android 13 o más nuevo.
- Confirmar CI en verde, revisar el tamaño del APK y probar una compilación `release` con ProGuard.

---

## Riesgos y cuidados

- **`minSdk` 21**: cambio visible para usuarios muy antiguos. Va en un paso aparte y avisado.
- **Apariencia**: Compose dibuja distinto que las vistas XML. Se igualan colores, tamaños, márgenes y textos, pero pueden quedar diferencias de unos píxeles. Revisar en pantalla.
- **Enlaces y pulsación larga**: `Linkify` se sustituye por anotaciones de Compose que abren la misma URL. Probar URL, correo y teléfono.
- **Teclado y voz**: el campo de texto de `MainActivity` y el reconocedor de voz necesitan prueba manual.
- **Permisos y notificaciones**: no cambiar la lógica de permisos ni de alarmas durante la migración.
- **Tema oscuro y colores dinámicos**: leer los colores del tema actual de la actividad para que el overlay de Android 12+ siga funcionando.
- **Fondo de diálogo**: las pantallas `MainActivity` y `DetailActivity` usan una ventana flotante con fondo 9-patch. Compose no debe pintar un fondo opaco encima.
- **CI**: cada commit dispara los dos workflows. Si algo falla, se corrige antes de continuar.
