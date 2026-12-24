# Lista de comprobación manual de Notable

Usar en un dispositivo o emulador con Android 13 o más nuevo (por el permiso de notificaciones). Marcar cada punto después de probarlo.

## Alta y captura de recordatorios
- [ ] Crear un recordatorio con título y texto largo (dos líneas). Aparece la notificación.
- [ ] Crear un recordatorio con el icono gris, verde, naranja y rojo. El icono cambia en la notificación y en la lista.
- [ ] Crear un recordatorio con el botón de voz (si el dispositivo tiene reconocimiento de voz).
- [ ] Compartir texto desde otra app con "Enviar a Notable". Se rellena el campo y se puede guardar.
- [ ] Editar un recordatorio existente desde la notificación (acción Editar). Se guarda con el mismo id y no se duplica en el historial.
- [ ] Mantener pulsado el botón de añadir (si está activada la preferencia). Guarda y deja la pantalla abierta.

## Notificaciones y acciones
- [ ] La notificación rápida ("Añadir") aparece si está activada la preferencia.
- [ ] Deslizar una notificación con "swipe" activado muestra la notificación de "Deshecho" y permite deshacer.
- [ ] Pulsar "Hecho" en la notificación o en el detalle abre el snackbar con Deshacer; al deshacer vuelve el recordatorio.
- [ ] Pulsar "Hecho" sin deshacer guarda el elemento en el historial (si está activado).
- [ ] La notificación de resumen agrupa los recordatorios activos y desaparece al no quedar ninguno.
- [ ] La acción al pulsar la notificación respeta la preferencia (detalle, editar o descartar).
- [ ] La prioridad baja/min de la notificación respeta la preferencia.
- [ ] "Mostrar en pantalla de bloqueo" cambia la visibilidad del contenido.

## Alarmas y reinicio
- [ ] Crear un recordatorio con hora futura. Llega la notificación a la hora (con alarma exacta si hay permiso, o inexacta si no).
- [ ] Un recordatorio con hora pasada aparece como alarma al abrir la app o al restaurar.
- [ ] Reiniciar el dispositivo. Los recordatorios activos y las alarmas futuras se vuelven a crear.
- [ ] Reinstalar o actualizar la app (PACKAGE_REPLACED). Se restauran las notificaciones.

## Historial
- [ ] Guardar un recordatorio completado. Aparece en Historial.
- [ ] Buscar por título y por texto largo. El filtro funciona y muestra "Sin resultados" si no hay coincidencias.
- [ ] Agrupar por color desde el menú. El orden cambia y se guarda al rotar.
- [ ] Deslizar un elemento descartado del historial para borrarlo. El snackbar permite deshacerlo.
- [ ] "Borrar historial" pide confirmación, borra los descartados y permite deshacer.
- [ ] Pulsar "Restaurar" en un elemento descartado. Se restaura el recordatorio.

## Ajustes
- [ ] Cambiar el tema oscuro (en la variante Pro) y reiniciar la pantalla. Se aplica.
- [ ] Cambiar el idioma de la app en Android 13+. Se aplica.
- [ ] En la variante Pro, cambiar el sonido de notificación y probar una alarma. Suena el sonido elegido (o silencio).
- [ ] Exportar copia de seguridad JSON. Se crea el archivo.
- [ ] Importar copia de seguridad JSON. Se restauran los elementos y se muestra el contador.

## Permisos y compatibilidad
- [ ] En Android 13+, denegar el permiso de notificaciones. Aparece el diálogo con acceso a ajustes.
- [ ] En Android 12+, probar sin permiso de alarmas exactas. No hay cierre inesperado y se usa alarma inexacta.
- [ ] En Android 15+, el contenido no queda tapado por las barras del sistema (pantalla principal, historial y ajustes).
- [ ] Extensión DashClock (si el lanzador la usa): muestra el número de recordatorios activos.

## Compilación
- [ ] `Build Android Debug APK` en verde y APK descargable como artefacto.
- [ ] `Revisión automática` en verde (incluye `lintDebug`).
- [ ] Sin avisos de Node.js 20 ni de acciones obsoletas en el commit.
