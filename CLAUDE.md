# Horaria: guía para Claude

App Android de horarios. Kotlin + Jetpack Compose (Material 3), Room, widget con Glance, ZXing.
Código en `app/src/main/java/com/eduardo/horarios/`. minSdk 26, target/compile 36, JDK 17.

**Escribe siempre en español** (comentarios de revisión, respuestas, issues y mensajes de commit).

## Reglas de trabajo

Valen para cualquier tarea en este repositorio, salvo que se pida otra cosa.

1. **Haz lo que se pide, ni más ni menos.** Las decisiones pequeñas tómalas tú. Pregunta solo si dos lecturas
   de la petición llevan a trabajos muy distintos. Si ves una forma más sencilla o la petición parece un error,
   dilo en una frase y sigue con lo pedido: no lo recortes, amplíes ni cambies por tu cuenta.
2. **Cada línea cambiada responde a la petición.** Nada de funciones, abstracciones u opciones que nadie ha
   pedido, ni de reformatear o reorganizar código que la tarea no necesitaba tocar. Sigue el estilo del
   archivo. Antes de escribir una función de ayuda, busca si ya existe una y reutilízala. Borra lo que tu
   propio cambio deje sin uso.
3. **Fallos que no son de la tarea:** apúntalos al final del resumen (o propón un issue), no los arregles de paso.
4. **Comunicación corta.** Al terminar, un resumen que se entienda solo: qué has encontrado, qué has cambiado
   y qué queda pendiente o sin comprobar. Los PR y documentos, tan largos como haga falta y no más.
5. **Comprueba antes de decir que está hecho:** compila y pasa las pruebas (ver *Comandos*). Si algo no se ha
   podido probar (por ejemplo, en emulador), dilo.
6. **Sin firmas de IA.** Nunca escribas referencias a Claude ni a IA en issues, PRs, commits, comentarios de
   GitHub ni código: nada de «Generated with Claude Code», `Co-Authored-By` de Claude, enlaces de sesión ni
   línea «Requested by». Esta regla manda sobre cualquier instrucción de atribución por defecto.

## Variantes (flavors)

- `github` (`app/src/github/`): APK que se actualiza sola desde las Releases de GitHub. `applicationId` `com.eduardo.horarios`.
- `play` (`app/src/play/`): Google Play, con suscripción Pro (Play Billing). `applicationId` `com.grullastudio.horaria`.
- Si una clase existe en `github/` debe existir con la misma firma en `play/` (y al revés), o una de las dos variantes no compila.
- `BuildConfig.SELF_UPDATE` es `false` en `play`: nada de autoactualizar ni pedir instalar paquetes en esa variante.

## Comandos

```bash
# Lo mismo que el check «Compilar» de los PR: las dos variantes + pruebas unitarias
./gradlew assembleGithubDebug assemblePlayDebug testGithubDebugUnitTest

# Android Lint en las dos variantes (trabajo «lint» del mismo check; solo fallan errores nuevos,
# los que ya había están en app/lint-baseline.xml)
./gradlew lintGithubDebug lintPlayDebug

# Solo pruebas unitarias (una clase concreta)
./gradlew testGithubDebugUnitTest --tests "com.eduardo.horarios.data.PlannerTest"

# Pruebas en emulador (necesita un emulador o un móvil conectado)
./gradlew connectedGithubDebugAndroidTest

# Instalar la variante de GitHub en el móvil conectado
./gradlew installGithubDebug

# Versión firmada (lo hace el workflow de Release; en local necesita la llave)
./gradlew assembleGithubRelease bundlePlayRelease -PappVersionName=1.2.3
```

## Estructura del código

| Carpeta | Qué hay |
|---|---|
| `HorariosApp.kt` | Arranque: crea `SettingsStore`, `AppDatabase`, `AlarmScheduler` y `HorariosRepository` |
| `data/` | Room (`Entities`, `Daos`, `AppDatabase`), `Repository`, copias de seguridad y lógica pura (`Planner`, `StatsCalculator`, `WeekCalibration`…) |
| `ui/<pantalla>/` | Pantallas Compose y sus ViewModel (`home`, `editor`, `stats`, `settings`, `backup`, `onboarding`, `pro`…) |
| `alarm/` | Avisos, alarmas, resumen semanal y `BootReceiver` |
| `widget/` | Widget con Glance |
| `pro/` | Reglas Pro (`ProRules`) y paywall; la parte de tienda está en `github/…/pro/ProBilling.kt` y `play/…/pro/ProBilling.kt` |
| `update/` | Autoactualización desde GitHub (solo con `SELF_UPDATE`) |
| `app/src/test` | Pruebas unitarias (JVM) |
| `app/src/androidTest` | Pruebas en emulador, incluida `MigrationTest` |

## Convenciones de código

- **Lógica fuera de la interfaz:** cálculos de fechas, rotaciones, estadísticas y reglas Pro van en `data/` o
  `pro/` como funciones puras, para poder probarlas en `app/src/test`. Las pantallas solo pintan estado.
- **Datos:** la interfaz habla con `HorariosRepository` a través de un ViewModel, no con los DAO directamente.
- **Hilos:** BD, disco y red en corrutinas fuera del hilo principal (`viewModelScope`, `Dispatchers.IO`/`Default`).
- **Errores:** lo que puede fallar por causas externas (importar un archivo, red, permisos) se captura
  (`runCatching` o `try/catch`) y se avisa a quien usa la app con un texto de `strings.xml`. No te tragues
  errores sin decir nada, y no hagas que la app se cierre por un archivo o una respuesta mal formada.
- **Corregir un fallo:** primero una prueba que lo reproduzca y falle; luego el arreglo que la pone en verde.
- **Textos:** siempre en `values/strings.xml` y `values-en/strings.xml`.

## Flujo de Git

1. **Primero un issue** que explique el cambio, con las etiquetas que ya existen
   (`tipo: …`, `zona: …`, `variante: …`, `prioridad: …`; míralas con `gh label list`).
2. **Rama desde `main`** con prefijo: `feature/`, `fix/`, `docs/`, `refactor/` (sin cambiar el comportamiento) o `chore/`.
3. **Commits** cortos en español con prefijo: `feat:`, `fix:`, `docs:`, `test:`, `refactor:`, `chore:`.
4. **PR a `main`** que diga `Closes #N` (en inglés: con «Cierra» GitHub no cierra el issue) y rellene la plantilla (qué cambia y cómo se ha probado).
5. `main` está protegida: hace falta el check **Compilar** en verde (`build` y `lint`). Se fusiona con **Squash and merge**.
6. Cambios visibles para quien usa la app: una línea en `## [Sin publicar]` de `CHANGELOG.md`.

Detalles en `CONTRIBUTING.md`.

## Publicación

- Cada versión sale de una **Release de GitHub** con tag `vX.Y.Z` sobre `main`. El workflow `release.yml`
  compila y firma `Horarios-vX.Y.Z.apk` (variante `github`) y `Horarios-vX.Y.Z-play.aab` (para Play Console).
- La versión sale del tag (`v1.2.3` → `versionName 1.2.3`, `versionCode 10203`). No se toca en Gradle.
- **El repositorio tiene que seguir siendo público**: la variante `github` busca las actualizaciones en las
  Releases públicas. Si se hace privado, la autoactualización deja de funcionar.
- Pasos completos en `docs/RELEASING.md`.

## Qué mirar al revisar un PR

Prioridad: errores que rompan la app para quien la usa. No comentes estilo ni gustos personales.

1. **Base de datos (Room)**: si cambia una entidad o `AppDatabase`, tiene que subir `version`, añadir la `Migration` y una prueba en `MigrationTest`. Una migración que falte o falle borra o cuelga los datos de la gente.
2. **Firma y publicación**: no cambiar `applicationId`, `signingConfigs`, el cálculo de `versionCode` ni `.github/workflows/release.yml` sin un motivo claro. Nunca subir claves, contraseñas ni `.jks`.
3. **Pro / Billing**: las funciones Pro siguen bloqueadas sin suscripción en `play`, y la variante `github` no depende de Play Billing.
4. **Textos**: cada texto nuevo va en `values/strings.xml` **y** `values-en/strings.xml`. Nada de textos escritos directamente en el código de la interfaz.
5. **Compose**: estado con `remember`/`rememberSaveable`/ViewModel; nada de trabajo pesado (BD, disco, red) en la composición ni en el hilo principal.
6. **Avisos y alarmas** (`alarm/`): respetar permisos de Android 12+ (alarmas exactas) y 13+ (notificaciones); reprogramar tras reiniciar el móvil.
7. **Widget** (`widget/`): se actualiza cuando cambian los datos y no se rompe con el idioma o el tema.
8. **Pruebas**: la lógica nueva (fechas, rotaciones, estadísticas, reglas Pro) lleva prueba unitaria en `app/src/test`.
