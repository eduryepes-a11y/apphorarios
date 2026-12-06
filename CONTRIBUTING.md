# Cómo trabajar en Horaria

## Requisitos

- Android Studio reciente (con JDK 17).
- Abre la carpeta del proyecto con **File › Open**, espera al *Gradle Sync* y pulsa ▶ **Run**.
- Para ejecutar en el móvil la versión de GitHub elige la variante `githubDebug` en **Build Variants**.

## Ramas

Usamos un flujo sencillo (GitHub Flow):

- **`main`** siempre compila y se puede publicar. No se sube nada directamente: todo entra por Pull Request.
- Cada cambio va en su propia rama, creada desde `main`:

  | Prefijo | Para | Ejemplo |
  |---|---|---|
  | `feature/` | funciones nuevas | `feature/exportar-pdf` |
  | `fix/` | correcciones | `fix/widget-idioma` |
  | `docs/` | documentación | `docs/readme` |
  | `refactor/` | reorganizar código sin cambiar lo que hace | `refactor/separar-planner` |
  | `chore/` | mantenimiento, dependencias, CI | `chore/actualizar-agp` |

- Cuando el PR se fusiona, la rama se borra.
- **`ui-screenshots`** es especial: la escribe el workflow *Pruebas en emulador* con las capturas de cada pantalla. No se trabaja en ella ni se borra.

## Commits

Mensajes cortos en español con un prefijo ([Conventional Commits](https://www.conventionalcommits.org/es/)):

```
feat: exportar el horario a PDF
fix: el widget no cambiaba de idioma
docs: explicar cómo publicar una versión
test: prueba para la racha diaria
refactor: separar el cálculo de semanas del Planner
chore: actualizar Compose BOM
```

## Pull Requests

1. Enlaza el issue que resuelve con `Closes #12` (en inglés: GitHub no entiende «Cierra» y el issue no se cerraría solo).
2. Rellena la plantilla: qué cambia y cómo lo has probado.
3. Espera a que el workflow **Compilar** salga en verde (trabajos `build` y `lint`).
4. Lee los comentarios de **Claude** en el PR: arregla lo que sea un fallo real o contesta por qué no lo es. Puedes pedirle cosas escribiendo `@claude` en un comentario.
5. Fusiona con **Squash and merge** para que cada PR sea un solo commit en `main`.
6. Si el cambio se nota para quien usa la app, añade una línea en `## [Sin publicar]` de [`CHANGELOG.md`](CHANGELOG.md).

## Pruebas

```bash
# Compilar las dos variantes y pasar las pruebas unitarias (lo mismo que hace CI)
./gradlew assembleGithubDebug assemblePlayDebug testGithubDebugUnitTest

# Android Lint en las dos variantes (lo mismo que el trabajo «lint» de CI)
./gradlew lintGithubDebug lintPlayDebug

# Pruebas en emulador (con un emulador o móvil conectado)
./gradlew connectedGithubDebugAndroidTest
```

- Lógica nueva (cálculos, fechas, reglas Pro…) → prueba unitaria en `app/src/test`.
- Cambios en la base de datos → subir la versión de Room, añadir la migración y una prueba en `MigrationTest`.
- Textos nuevos → siempre en `values/strings.xml` **y** `values-en/strings.xml`.

## Issues y etiquetas

| Etiqueta | Significado |
|---|---|
| `tipo: bug` / `tipo: mejora` / `tipo: docs` / `tipo: pruebas` / `tipo: ci` / `tipo: mantenimiento` | Qué clase de trabajo es |
| `zona: …` | Parte de la app (hoy, semana, widget, avisos, estadísticas, pro, copias, ajustes) |
| `variante: github` / `variante: play` | Si solo afecta a una de las dos versiones |
| `prioridad: alta` / `media` / `baja` | Urgencia |
| `estado: por revisar` / `bloqueado` | Seguimiento |

Cada issue se asigna a un **hito** con la versión en la que saldrá (`v1.8.1`, `v1.9.0`…).

## Publicar

Ver [`docs/RELEASING.md`](docs/RELEASING.md).
