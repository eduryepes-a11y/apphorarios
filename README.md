# Horaria 🐦

[![Compilar](https://github.com/eduryepes-a11y/apphorarios/actions/workflows/build.yml/badge.svg)](https://github.com/eduryepes-a11y/apphorarios/actions/workflows/build.yml)
[![Pruebas en emulador](https://github.com/eduryepes-a11y/apphorarios/actions/workflows/ui-tests.yml/badge.svg)](https://github.com/eduryepes-a11y/apphorarios/actions/workflows/ui-tests.yml)
[![Última versión](https://img.shields.io/github/v/release/eduryepes-a11y/apphorarios)](https://github.com/eduryepes-a11y/apphorarios/releases/latest)

App Android para crear horarios semanales, activar uno y recibir avisos de cada actividad.
Hecha con Kotlin, Jetpack Compose y Material 3.

**📲 Descargar:** en Google Play como *Horaria*, o [el APK de la última versión](https://github.com/eduryepes-a11y/apphorarios/releases/latest/download/Horarios.apk) (todas en [Releases](https://github.com/eduryepes-a11y/apphorarios/releases)).
La versión de GitHub avisa sola cuando hay una nueva y se actualiza con un toque.

## Funciones

- **Varios horarios** («Semana normal», «Vacaciones»…): crear, duplicar, activar uno o dejar que se activen solos en unas fechas.
- **Actividades** con icono, color, días, horas y notas; semanales, de un solo día, en **semanas alternas** (A/B/C/D) o por **turnos rotativos**.
- **Avisos** antes y al empezar cada actividad, modo alarma y pantalla de diagnóstico.
- **Hoy** (línea de tiempo) y **Semana** (cuadrícula con arrastrar y soltar).
- **Excepciones**: saltar una actividad un día, días libres y «Voy con retraso».
- **Plantillas**, pegar una lista de actividades y bienvenida en 3 pasos.
- **Progreso**: horas por actividad, hábitos, rachas, constancia y exportar a CSV.
- **Widget** configurable con las actividades del día.
- **Copia de seguridad** automática, compartir horarios por archivo o **QR**, exportar como imagen o `.ics`.
- **Temas** claro/oscuro con 8 colores, en **español e inglés**.

## Variantes

| Variante | Dónde se publica | Paquete | Particularidades |
|---|---|---|---|
| `github` | APK en Releases | `com.eduardo.horarios` | Autoactualización; todo desbloqueado |
| `play` | Google Play | `com.grullastudio.horaria` | Sin autoactualizador; Horaria Pro de pago único |

## Estructura

```
app/src/
├── main/java/com/eduardo/horarios/
│   ├── data/      Room (horarios, actividades), cálculos y copias de seguridad
│   ├── alarm/     AlarmManager, avisos, historial y notificaciones
│   ├── widget/    Widget con Jetpack Glance
│   ├── update/    Comprobar, descargar e instalar actualizaciones
│   ├── pro/       Reglas de Horaria Pro
│   └── ui/        Pantallas Compose (home, editor, schedules, stats, settings…) y tema
├── github/        Código solo de la variante github
├── play/          Código solo de la variante play (facturación de Google Play)
├── test/          Pruebas unitarias
└── androidTest/   Pruebas en emulador
docs/              Política de privacidad (GitHub Pages) y guía de publicación
.github/           Workflows, plantillas de issues y de PR
```

Los textos están en `res/values` (español) y `res/values-en` (inglés).

## Desarrollo

1. Android Studio → **File › Open** → carpeta del proyecto.
2. Espera al *Gradle Sync* y pulsa ▶ **Run**.

```bash
./gradlew assembleGithubDebug assemblePlayDebug testGithubDebugUnitTest   # lo mismo que CI
./gradlew connectedGithubDebugAndroidTest                                 # con un emulador abierto
```

## Pruebas automáticas

- **Compilar** ([`build.yml`](.github/workflows/build.yml)): en cada push y PR compila las dos variantes y pasa las pruebas unitarias.
- **Pruebas en emulador** ([`ui-tests.yml`](.github/workflows/ui-tests.yml)): en cada push a `main` recorre la app en Android 14 y 16, en español/claro e inglés/oscuro, y comprueba las migraciones de la base de datos.
  Las capturas de todas las pantallas se guardan en la rama [`ui-screenshots`](../../tree/ui-screenshots); si algo falla, también un `FALLO_*.png`.
- **Revisión de Claude** ([`claude-code-review.yml`](.github/workflows/claude-code-review.yml)): en cada PR, Claude lee los cambios y comenta los posibles fallos siguiendo [`CLAUDE.md`](CLAUDE.md). Escribe `@claude` en un comentario para preguntarle algo. Más en [`docs/REVISION-CLAUDE.md`](docs/REVISION-CLAUDE.md).

## Contribuir y publicar

- Cómo trabajar con ramas, commits y PR: [`CONTRIBUTING.md`](CONTRIBUTING.md)
- Cómo publicar una versión y la llave de firma: [`docs/RELEASING.md`](docs/RELEASING.md)
- Qué ha cambiado en cada versión: [`CHANGELOG.md`](CHANGELOG.md)
- Problemas de seguridad: [`SECURITY.md`](SECURITY.md)
