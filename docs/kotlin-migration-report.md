# Informe de migración a Kotlin (fases 0 a 7)

Rama: `kotlin-migration` (creada desde `modernize`).

## Resumen

- Todos los archivos Java de la app se pasaron a Kotlin (19 archivos, ~3.340 líneas). No queda ningún `.java` en el código fuente.
- Se eliminó AndroidAnnotations y su procesador de anotaciones. Las pantallas usan `findViewById`, listeners normales y nombres de clase sin guion bajo.
- Los manifest de `notableLibrary` y `notablePro` apuntan ahora a `MainActivity` y `DetailActivity` (sin `_`).
- Kotlin 1.9.24 con `jvmTarget` 17 en los dos módulos.
- Sin cambios de comportamiento previstos: mismos pasos, mismos textos, misma base de datos (`notifs.db`, versión 8), mismas claves de preferencias y mismas acciones de notificación.

## Fases

- **Fase 0**: rama nueva y lista de pruebas manuales (`docs/manual-test-checklist.md`).
- **Fase 1**: plugin de Kotlin en `notableLibrary` y `notablePro`, versiones de `kotlin-stdlib` sin forzar, y primera clase Kotlin (`DynamicColorsHelper`).
- **Fase 2**: retirada de AndroidAnnotations. `MainActivity` y `DetailActivity` pasaron a Kotlin como piloto; después el resto de componentes.
- **Fase 3**: modelo y utilidades en Kotlin (`NotificationItem`, `NotificationDataSource`, `BackupHelper`, `InsetsHelper`, `MenuHandler`, `CursorRecyclerViewAdapter`, `NotificationAdapter`, `NotificationBuilder`, `UndoSnackbar`).
- **Fase 4**: servicios y receptores en Kotlin (`NotificationService`, `NotificationActionReceiver`, `DeviceBootListener`, `DeskClockExtension`, `NotableApplication`).
- **Fase 5**: pantallas restantes en Kotlin (`HistoryActivity`, `PreferencesActivity` y `MainActivity` de `notablePro`).
- **Fase 6**: limpieza. Se retiraron dos JAR locales que no estaban declarados en Gradle (`notableLibrary/libs/dashclock-api-r1.1.jar` y `nineoldandroids-2.4.0.jar`). Se revisaron las librerías externas: se conservan `MaterialPreferenceLibrary`, `humanize-slim` y `dashclock-api` porque la app sigue usándolas. Se añadió una regla de ProGuard para los métodos `onClick` de los layouts.
- **Fase 7**: verificación. Compilación local `assembleDebug` y `lintDebug` en verde. Los dos workflows de CI deben pasar en el último commit de la rama. La lista de pruebas manuales queda pendiente de ejecutar en un dispositivo o emulador Android, porque el entorno de trabajo no tiene dispositivo ni emulador.

## Decisiones y notas

- Se mantuvieron los nombres de métodos del modelo (`getID`, `setTitle`, etc.) para que la conversión no cambiara llamadas ni comportamiento entre archivos.
- `NotificationBuilder.updateSummary` sigue siendo estático (`@JvmStatic`) y las utilidades son `object` con métodos `@JvmStatic`.
- `NotificationService` sigue siendo un `object` con un ejecutor de un solo hilo, igual que antes.
- No se añadió Jetpack Compose (fase 8, opcional).
- No se cambió la versión mínima de Android (`minSdk` 14) ni el esquema de la base de datos.

## Pendiente

- Ejecutar `docs/manual-test-checklist.md` en un dispositivo real o emulador, sobre todo alarmas exactas, permiso de notificaciones en Android 13+, reinicio del dispositivo, backup/restore y la extensión DashClock.
- Probar una compilación `release` con firma para confirmar que ProGuard no elimina nada necesario.
