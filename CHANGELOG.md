# Historial de cambios

Todos los cambios que se notan en la app, de más nuevo a más antiguo.
Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y [versionado semántico](https://semver.org/lang/es/).
Las notas completas, en español e inglés, están en cada [Release](https://github.com/eduryepes-a11y/apphorarios/releases).

## [Sin publicar]

## [1.11.0] - 2026-12-19
### Cambiado
- Horaria Pro pasa a ser un pago único (Pro para siempre) en vez de una suscripción mensual.

## [1.10.0] - 2026-12-16
### Añadido
- Vista de mes dentro de Semana: el mes de un vistazo con lo que se sale de la semana normal (actividades de un día, turnos, cambios de un día, días libres y horarios con fechas automáticas). Tocar un día lo abre en Hoy.

## [1.9.0] - 2026-12-08
### Añadido
- Actividades que pasan la medianoche, como un turno de 22:00 a 06:00: se ven, avisan y cuentan como una sola.
- Cambiar la hora de una actividad solo un día, desde la actividad o arrastrándola en Semana.
- Importar un calendario `.ics` (Google Calendar, Outlook…): sus eventos semanales y los próximos pasan a un horario nuevo.

## [1.8.2] - 2026-12-08
### Corregido
- El widget mostraba «${it.emoji} ${it.name}» en vez del nombre del horario, y algo parecido en la vista de la semana.
- Al exportar a calendario, las actividades que acaban a las 24:00 salían acabando a las 23:00.

## [1.8.1] - 2026-12-06
### Corregido
- Progreso se quedaba en blanco si el horario no tenía actividades seguidas (o solo citas sueltas).
- El QR de «Compartir horario» no se podía importar: ahora se lee con la cámara del móvil o con el botón de escanear en Mis horarios.

## [1.8.0] - 2026-11-30
### Añadido
- Arrastrar y soltar actividades entre horas y entre días en la vista Semana.
- Exportar el horario como imagen para compartirlo.
- Compartir un horario con un código QR que se puede importar.
- Racha de días completados y comparación con la semana anterior en Progreso.
- Exportar a `.ics` para Google Calendar u Outlook (Pro).
- Widget configurable: hoy, hoy y mañana, o semana (Pro).

## [1.7.4] - 2026-11-30
### Corregido
- El widget no cambiaba de idioma al cambiarlo en la app o en el móvil.

## [1.7.3] - 2026-11-05
### Cambiado
- Se activa R8 (reducción y ofuscación) para cumplir los requisitos de calidad de Google Play.

## [1.7.2] - 2026-09-29
### Corregido
- El inglés funciona bien en la versión de Google Play (se incluyen todos los idiomas en el paquete).

## [1.7.1] - 2026-09-28
### Cambiado
- Ajustes de empaquetado para Google Play (paquete `com.grullastudio.horaria`).

## [1.7.0] - 2026-09-28
### Cambiado
- La app pasa a llamarse **Horaria**. Preparada para Google Play, gratis con suscripción opcional Horaria Pro (en la versión de GitHub todo sigue desbloqueado).
### Corregido
- Al renombrar un horario ya no se tocan otros ajustes.
- Un horario nuevo pasa a ser el activo si no había ninguno.

## [1.6.1] - 2026-09-27
### Corregido
- Las cuatro letras de semanas alternas (A B C D) caben en cualquier móvil.

## [1.6.0] - 2026-09-27
### Añadido
- Semanas alternas de 2, 3 o 4 semanas, con botón «¿Qué semana es esta?».
- Horarios por turnos rotativos (días de trabajo y de descanso).
- Consejo para guardar la copia de seguridad en Drive.
### Corregido
- Una actividad podía guardarse en el día equivocado al pulsar «Añadir» justo después de cambiar de día.

## [1.5.0] - 2026-09-27
### Añadido
- Horarios que se activan solos en unas fechas (vacaciones, exámenes…).
- Semanas alternas A/B.
- Copia de seguridad automática diaria (se guardan las 7 últimas).

## [1.4.2] - 2026-09-26
### Cambiado
- Una semana cuenta para la racha de un hábito cuando se hace todos los días que le tocan; días libres y saltados no penalizan.
- Calendario de constancia más claro.

## [1.4.1] - 2026-09-26
### Cambiado
- Las actividades de un solo día ya no aparecen como hábito.
- Mensaje explicativo en Progreso cuando aún no hay datos.

## [1.4.0] - 2026-09-26
### Añadido
- Nueva pantalla Progreso: horas por actividad, retrasos, saltos, constancia de 12 semanas y racha semanal de hábitos.
- Periodos de 7, 28 o 90 días y exportación a CSV.
- Resumen semanal opcional el domingo.
### Eliminado
- La racha global y el dato fijo de «horas programadas».

## [1.3.0] - 2026-09-25
### Añadido
- Actividades de un solo día.
- Interruptor «Seguir en Progreso» por actividad.
### Cambiado
- Pantalla Hoy más compacta y Ajustes más claros.

## [1.2.1] - 2026-09-25
### Cambiado
- Actividades con el mismo nombre se suman en Progreso.
- Los avisos de permisos se pueden cerrar durante una semana.
### Corregido
- La bienvenida a veces no pasaba a la pantalla Hoy.
- Pegar una lista podía impedir volver atrás.

## [1.2.0] - 2026-09-24

## [1.1.1] - 2026-09-24
### Corregido
- Instalación de actualizaciones.

## [1.1.0] - 2026-09-24
### Añadido
- Marcar actividades como hechas, también desde la notificación.
- Estadísticas, copia de seguridad y compartir horarios.
- Tema claro/oscuro con 8 colores, y español e inglés.

## [1.0.0] - 2026-09-24
### Añadido
- Primera versión: varios horarios, avisos, vista día y semana, y widget.

[Sin publicar]: https://github.com/eduryepes-a11y/apphorarios/compare/v1.11.0...HEAD
[1.11.0]: https://github.com/eduryepes-a11y/apphorarios/releases/tag/v1.11.0
[1.10.0]: https://github.com/eduryepes-a11y/apphorarios/releases/tag/v1.10.0
[1.9.0]: https://github.com/eduryepes-a11y/apphorarios/releases/tag/v1.9.0
[1.8.2]: https://github.com/eduryepes-a11y/apphorarios/releases/tag/v1.8.2
[1.8.1]: https://github.com/eduryepes-a11y/apphorarios/releases/tag/v1.8.1
[1.8.0]: https://github.com/eduryepes-a11y/apphorarios/releases/tag/v1.8.0
