# Horaria: guía para Claude

App Android de horarios. Kotlin + Jetpack Compose (Material 3), Room, widget con Glance, ZXing.
Código en `app/src/main/java/com/eduardo/horarios/`. minSdk 26, target/compile 36, JDK 17.

**Escribe siempre en español** (comentarios de revisión, respuestas y mensajes de commit).

## Variantes (flavors)

- `github` (`app/src/github/`): APK que se actualiza sola desde las Releases de GitHub. `applicationId` `com.eduardo.horarios`.
- `play` (`app/src/play/`): Google Play, con suscripción Pro (Play Billing). `applicationId` `com.grullastudio.horaria`.
- Si una clase existe en `github/` debe existir con la misma firma en `play/` (y al revés), o una de las dos variantes no compila.
- `BuildConfig.SELF_UPDATE` es `false` en `play`: nada de autoactualizar ni pedir instalar paquetes en esa variante.

## Comprobar un cambio

```bash
./gradlew assembleGithubDebug assemblePlayDebug testGithubDebugUnitTest
```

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

## Normas del repositorio

- Todo entra por Pull Request a `main`, con fusión *Squash and merge*. Ver `CONTRIBUTING.md`.
- Commits con prefijo: `feat:`, `fix:`, `docs:`, `test:`, `chore:`.
- Cambios visibles para quien usa la app: una línea en `## [Sin publicar]` de `CHANGELOG.md`.
