# Publicar una versión de Horaria

Cada versión sale de una **Release de GitHub**. Al publicarla, el workflow
[`release.yml`](../.github/workflows/release.yml) compila y firma:

- `Horarios-vX.Y.Z.apk`: variante `github`, para instalar directamente. Se autoactualiza.
- `Horarios-vX.Y.Z-play.aab`: variante `play`, para subir a Google Play Console.

El número de versión sale del tag (`v1.2.3` → `versionName 1.2.3`, `versionCode 10203`).
No hay que tocarlo en Gradle.

## Una sola vez: la llave de firma

Todas las versiones tienen que ir firmadas con **la misma llave**; si no, no se pueden instalar encima.

1. En Android Studio: **Build › Generate Signed App Bundle or APK… › APK › Create new…** y crea `horarios-key.jks`
   (apunta la contraseña y el alias). Guárdala en un sitio seguro: **si la pierdes no podrás publicar actualizaciones**.
2. Copia la llave en base64 (PowerShell):
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\ruta\horarios-key.jks")) | Set-Clipboard
   ```
3. En GitHub: **Settings › Secrets and variables › Actions › New repository secret** y crea estos 4:

   | Nombre | Valor |
   |---|---|
   | `KEYSTORE_BASE64` | lo que has copiado en el paso 2 |
   | `KEYSTORE_PASSWORD` | contraseña del keystore |
   | `KEY_ALIAS` | alias (p. ej. `horarios`) |
   | `KEY_PASSWORD` | contraseña de la key |

> Nunca subas el `.jks` al repositorio. El `.gitignore` ya ignora `*.jks` y `*.keystore`.

## Cada versión nueva

1. Comprueba que `main` está en verde (workflow **Compilar** y, si puede ser, **Pruebas en emulador**).
2. Mueve lo que haya en `## [Sin publicar]` de [`CHANGELOG.md`](../CHANGELOG.md) a una sección con la versión y la fecha, y fusiónalo en `main` con un PR.
3. En GitHub: **Releases › Draft a new release**.
4. En *Choose a tag* escribe la versión nueva, p. ej. `v1.8.1` (siempre mayor que la anterior) → *Create new tag* sobre `main`.
5. Pega las novedades en la descripción (la app las enseña al actualizar) y pulsa **Publish release**.
6. En unos 5 minutos el APK y el `.aab` aparecen adjuntos en la Release.
   Desde ese momento, quien tenga la variante `github` verá «🎉 Nueva versión» al abrir la app.
7. Sube el `.aab` a Google Play Console.

## Cómo elegir el número

Seguimos [versionado semántico](https://semver.org/lang/es/):

- `1.8.0 → 1.8.1`: solo correcciones.
- `1.8.0 → 1.9.0`: funciones nuevas.
- `1.8.0 → 2.0.0`: cambios grandes que rompen algo (por ejemplo, copias de seguridad incompatibles).
