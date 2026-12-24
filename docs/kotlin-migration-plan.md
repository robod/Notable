# Plan de migración de Notable a Kotlin (sin Compose)

Objetivo: pasar la app de Java a Kotlin manteniendo las vistas XML actuales y el mismo comportamiento. Cada paso es pequeño, se puede revisar por separado y deja la app compilando y en verde en CI.

Estado de partida (rama `modernize`, commit `e64d854`):

- Java: ~3.340 líneas en 19 archivos (`notableLibrary` y `notablePro`).
- Android Gradle Plugin 8.5.2, Gradle 8.7, `compileSdk`/`targetSdk` 36, `minSdk` 14.
- Kotlin ya está en el classpath de forma indirecta (dependencias fuerzan `kotlin-stdlib` 1.8.20), pero no hay ningún archivo `.kt` ni el plugin aplicado.
- Usa AndroidAnnotations (`@EActivity`, `@EFragment`, etc.) con procesador de anotaciones. Genera clases como `MainActivity_`, `DetailActivity_` y `NotableApplication_`, y el manifest declara esas clases generadas.
- Librerías: AppCompat, Material, RecyclerView, CoordinatorLayout, Fragment, multidex, `dashclock-api`, `humanize-slim`, `MaterialPreferenceLibrary` (JitPack), y dos JAR locales (`dashclock-api-r1.1.jar`, `nineoldandroids-2.4.0.jar`).
- Datos: SQLite propio (`NotificationDataSource`).
- Sin pruebas automáticas.
- CI: `android.yml` (compila y sube el APK) y `checks.yml` (compila y ejecuta `lintDebug`).

Reglas para todos los pasos:

1. Un paso = un commit (o un PR pequeño) con un solo tema.
2. El build y CI deben quedar en verde antes de pasar al siguiente paso.
3. No cambiar comportamiento ni textos en los pasos de conversión. Las mejoras de UI van después.
4. Probar la app a mano en los pasos que tocan notificaciones, alarmas, permisos o arranque.
5. No borrar archivos Java hasta que su equivalente Kotlin esté probado.

---

## Fase 0. Preparación y red de seguridad

**Paso 0.1 — Crear la rama y comprobar la base**
- Crear la rama `kotlin-migration` desde `modernize`.
- Confirmar que `Build Android Debug APK` y `Revisión automática` salen en verde.
- Revisión: sin cambios de código.

**Paso 0.2 — Lista de comprobación manual**
- Añadir al repo una lista corta de pruebas manuales (en `docs/`): capturar una notificación, crear recordatorio, borrarlo, deshacer, historial, preferencias, reinicio del dispositivo, permiso de notificaciones en Android 13+, backup/restore.
- Revisión: solo documentación.

---

## Fase 1. Configurar Kotlin en el build

**Paso 1.1 — Aplicar el plugin de Kotlin en `notableLibrary`**
- Añadir `org.jetbrains.kotlin.android` al classpath en el `build.gradle` raíz y aplicarlo en `notableLibrary/build.gradle`.
- Fijar una versión de Kotlin compatible con AGP 8.5.2 y Java 17, y alinear la versión forzada de `kotlin-stdlib` en `resolutionStrategy` para evitar conflictos.
- No convertir archivos todavía.
- Verificación: build y CI en verde, APK igual.
- Revisión: solo cambios de Gradle.

**Paso 1.2 — Aplicar el plugin de Kotlin en `notablePro`**
- Mismo plugin en `notablePro/build.gradle`.
- Verificación y revisión igual que el paso anterior.

**Paso 1.3 — Primera clase Kotlin de prueba**
- Convertir una clase pequeña y sin anotaciones ni Android especial (por ejemplo `utils/DynamicColorsHelper.java`) a Kotlin.
- Verificación: build, CI y APK en verde.
- Revisión: un archivo `.java` eliminado y un `.kt` equivalente.

---

## Fase 2. Quitar AndroidAnnotations

AndroidAnnotations no funciona igual con Kotlin y es la causa de los avisos de `MainActivity_`/`DetailActivity_` en el manifest. Conviene quitarlo antes de convertir las pantallas.

**Paso 2.1 — Inventario y plan de sustitución**
- Listar cada uso de anotaciones (`@EActivity`, `@EFragment`, `@EApplication`, `@ViewById`, `@Click`, `@StringRes`, `@AfterViews`, etc.) y su reemplazo manual (findViewById, ViewBinding, `onCreate`, listeners).
- Revisión: solo documento o comentario en el PR.

**Paso 2.2 — Quitar AndroidAnnotations de una pantalla piloto**
- Elegir la pantalla más simple (`DetailActivity`).
- Sustituir las anotaciones por código Android normal, cambiar el manifest de `DetailActivity_` a `DetailActivity` y quitar el `annotationProcessor` solo si ya no queda ningún uso.
- Verificación: build, CI y prueba manual de esa pantalla.
- Revisión: una sola pantalla y manifest.

**Paso 2.3 — Quitar AndroidAnnotations del resto de componentes**
- Un commit por componente (`MainActivity`, `PreferencesActivity`, `HistoryActivity`, adaptadores y vistas).
- Quitar `annotationProcessor` y la dependencia `androidannotations-api` al final del paso, cuando no queden anotaciones.
- Verificación: CI en verde y avisos de `AndroidManifest.xml` desaparecen.
- Revisión: diffs pequeños por componente.

---

## Fase 3. Convertir modelo y utilidades (sin UI)

Orden sugerido, un commit por archivo:

1. `NotificationItem` (modelo).
2. `NotificationDataSource` (SQLite; probar crear, borrar y listar recordatorios).
3. `BackupHelper`.
4. `DynamicColorsHelper`, `InsetsHelper` (si no se hizo antes).
5. `CursorRecyclerViewAdapter`.
6. `NotificationBuilder` (textos y formato; comparar notificación generada antes y después).
7. `UndoSnackbar`.

Verificación de cada paso: build, CI y prueba manual del flujo afectado.

---

## Fase 4. Servicios y receptores (lógica crítica)

Un commit por archivo, con prueba manual obligatoria:

1. `NotificationActionReceiver`.
2. `DeviceBootListener` (reiniciar el dispositivo o simular el intent de arranque).
3. `NotificationService` (capturar y reprogramar notificaciones).
4. `DeskClockExtension` (opcional; depende de `dashclock-api`).

Verificación: notificación capturada, recordatorio disparado a la hora correcta, acción de borrar/deshacer, reinicio conserva recordatorios.

---

## Fase 5. Pantallas

Un commit por pantalla, en este orden (de menor a mayor riesgo):

1. `DetailActivity` (si no se hizo en la fase 2, se convierte aquí).
2. `HistoryActivity`.
3. `PreferencesActivity`.
4. `NotableApplication`.
5. `MainActivity` (la más grande, ~487 líneas).
6. `notablePro/.../MainActivity` (~19 líneas).

En cada paso:
- Mantener los mismos layouts XML y recursos.
- Cambiar el manifest solo si cambia el nombre de la clase.
- Verificación: build, CI y prueba manual de la pantalla.

---

## Fase 6. Dependencias viejas y limpieza

**Paso 6.1 — Revisar librerías abandonadas**
- Decidir por cada una: conservar, actualizar o sustituir por código propio o AndroidX:
  - `MaterialPreferenceLibrary` (JitPack, sin mantenimiento) → preferencia AndroidX o pantalla propia.
  - `humanize-slim` (JitPack) → sustituir por utilidad Kotlin pequeña o actualizar.
  - `nineoldandroids-2.4.0.jar` → ya no hace falta en versiones modernas de Android; retirar si no se usa.
  - `dashclock-api` → conservar si se mantiene la extensión DashClock; si no, retirar.
- Un commit por librería retirada, con CI en verde.

**Paso 6.2 — Limpieza final**
- Quitar restos de Java y anotaciones, revisar `proguard-rules.txt`, y confirmar que no quedan avisos de compilación del manifest.
- Revisión: solo limpieza, sin cambio de comportamiento.

---

## Fase 7. Verificación final

- Pasar la lista de comprobación manual completa en un dispositivo o emulador Android moderno (Android 13+ para permisos de notificaciones).
- Confirmar CI en verde en `modernize`/rama de migración.
- Generar un APK de prueba y revisar tamaño y inicio.
- Revisión: informe breve con resultados.

---

## Fase 8 (opcional, después). Jetpack Compose

Solo cuando la fase 7 esté cerrada. Migrar pantalla por pantalla, empezando por una pantalla secundaria (`DetailActivity` o `HistoryActivity`), y mantener cada una en un PR separado.

---

## Riesgos y cuidados

- **Alarmas exactas y permisos**: Android 12+ pide permiso para alarmas exactas y Android 13+ para notificaciones. No cambiar esta lógica durante la conversión.
- **Arranque del dispositivo**: `DeviceBootListener` debe seguir reprogramando recordatorios tras reiniciar.
- **Base de datos**: no cambiar el esquema de SQLite en los pasos de conversión; así se conservan los datos del usuario.
- **minSdk 14**: si se sube la versión mínima, hacerlo en un paso aparte y avisado.
- **Kotlin y Java mezclados**: permitido durante toda la migración. No hace falta convertir todo de golpe.
- **CI**: cada commit dispara los dos workflows. Si un paso rompe el build, se corrige antes de continuar.
