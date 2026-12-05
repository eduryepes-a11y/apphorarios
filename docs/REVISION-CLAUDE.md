# Revisión automática con Claude

Cada vez que abres un Pull Request (o subes cambios a uno), Claude lo lee y deja
comentarios en las líneas donde ve un posible fallo. Si todo está bien, deja un
comentario diciéndolo. Sigue las pautas de [`CLAUDE.md`](../CLAUDE.md).

- No aprueba ni bloquea el PR: solo opina. Tú decides.
- No revisa PRs en borrador. Pulsa **Ready for review** cuando quieras la revisión.
- En cualquier comentario puedes escribir `@claude` y una petición, por ejemplo
  `@claude ¿esto rompe la migración?` o `@claude aplica lo que comentaste`.

## Activarlo (una sola vez)

1. **Instala la app de Claude en GitHub**: entra en <https://github.com/apps/claude>,
   pulsa **Install** (o **Configure**), elige *Only select repositories* →
   `apphorarios` → **Install**.
2. **Crea el token** en tu ordenador, en una terminal con Claude Code instalado:
   `claude setup-token`. Se abre el navegador, aceptas y la terminal muestra un
   token que empieza por `sk-ant-oat…`. Cópialo.
3. **Guárdalo como secret** en GitHub: repositorio → **Settings** →
   **Secrets and variables** → **Actions** → **New repository secret**.
   - Name: `CLAUDE_CODE_OAUTH_TOKEN`
   - Secret: pega el token → **Add secret**.

Mientras no exista el secret, la revisión se salta sin dar error.

## Coste

- Usa tu suscripción de Claude (Pro/Max), no se paga aparte: cada revisión gasta
  parte del mismo límite de uso que usas en Claude.
- Los minutos de GitHub Actions son gratis porque el repositorio es público.
- Las revisiones solo se lanzan con PRs de ramas de este repositorio (GitHub no
  pasa el secret a PRs que vienen de forks), así que nadie de fuera gasta tu cuota.

## Quitarlo

Borra `.github/workflows/claude-code-review.yml` (revisión automática) y/o
`.github/workflows/claude.yml` (`@claude`), y el secret.
