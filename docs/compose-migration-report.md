# Informe de migración de Notable a Jetpack Compose

Rama: `compose-migration` (parte de `modernize`). Fases 0 a 5 del plan completas.

## Qué se hizo

- **Build**: `minSdk` 21, Jetpack Compose (BOM 2024.06.00, `ui`, `foundation`, `material3`, `activity-compose`). `DetailActivity`, `MainActivity`, `HistoryActivity` y `PreferencesActivity` usan `setContent` y conservan su nombre, su tema y su entrada en el manifest.
- **Fase 1 — Detalle**: `DetailScreen.kt`. Texto con enlaces y copiado al pulsar largo, alarma, botones cerrar/editar/hecho, snackbar con Deshacer, menú con historial y ajustes.
- **Fase 2 — Alta**: `MainScreen.kt`. Selector de color con estado seleccionado, campo multlínea con teclado automático, voz, botón de añadir activo al escribir y pulsación larga para guardar sin cerrar. Se mantienen los intentos de compartir, el guardado automático (AUTO_SEND y respuesta directa), el permiso de notificaciones en Android 13+ y su diálogo.
- **Fase 3 — Historial**: `HistoryScreen.kt`. Búsqueda, agrupación por color, lista en el mismo orden y filtro, vista vacía con los mismos textos, restaurar, deslizar solo descartados con Deshacer, borrar historial con confirmación y Deshacer. La consulta devuelve una lista de `NotificationItem` (`NotificationDataSource.queryItems`) con el mismo `WHERE` y `ORDER BY`. La posición de la lista y la agrupación se conservan al girar. En Android 15+ se aplica el padding de las barras del sistema.
- **Fase 4 — Ajustes**: `PreferencesScreen.kt`. Mismas claves y valores por defecto: `onClickAction`, `shortcut`, `show_on_lock_screen`, `enable_history`, `expand_buttons`, `swipe`, `save_on_long_click`, `priority`, `notification_sound`, `app_language`, `dark_theme`. Se mantienen exportar/importar copia de seguridad, selector de sonido (solo Plus), idioma de la app (Android 13+, desactivado antes con su aviso), tema oscuro (solo Plus) y la reconstrucción de notificaciones en `onPause`. La variante Pro se detecta con el recurso booleano `pro_features`, que el módulo Pro sobrescribe.
- **Fase 5 — Limpieza**: se borran los layouts y menús XML, `xml_preferences.xml`, `NotificationAdapter`, `CursorRecyclerViewAdapter`, `UndoSnackbar`, `InsetsHelper` y la clase `MainActivity` de la variante Pro (sin uso desde el manifest). Los ids de menú que usa `MenuHandler` pasan a `values/ids.xml`. Se quitan las dependencias que ya no se usan: `recyclerview`, `coordinatorlayout`, `material` y `MaterialPreferenceLibrary`. En `proguard-rules.txt` se quita la regla de `onClick` por XML y se corrigen los `-keepclasseswithmembernames` por `-keepclasseswithmembers` (avisado por lint; antes impedía compilar `release`).
- **Compartido**: `ThemeAttrs.kt` lee colores e iconos del tema de la actividad (tema claro, oscuro y colores dinámicos de Android 12+). Las pantallas nuevas no pintan fondo opaco donde la ventana usa el fondo 9-patch (`DetailActivity` y `MainActivity`).

## Comprobado

- `./gradlew assembleDebug lintDebug`: BUILD SUCCESSFUL, sin errores de lint.
- `./gradlew assembleRelease`: BUILD SUCCESSFUL; APK release con R8 de unos 3,1 MB.
- Avisos de compilación: solo deprecaciones de Java (`PreferenceManager`, `startActivityForResult`) y avisos de versión de AGP/`buildConfig`, ya presentes antes.

## Pendiente de prueba manual

- No hay dispositivo ni emulador en este entorno. Falta pasar `docs/manual-test-checklist.md` en un dispositivo Android 13 o más nuevo y revisar la apariencia (márgenes, tamaños de letra e iconos pueden variar unos píxeles respecto a XML).
- Probar en Android 15 el padding de las barras del sistema en historial y ajustes.
- Probar el sonido de notificación en la variante Pro.
