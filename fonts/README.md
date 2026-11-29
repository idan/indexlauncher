# Allo

Allo 1.1.1 by [Josh Puckett](https://allo.joshpuckett.me/), vendored unchanged from
[Allo-1.1.1.zip](https://allo.joshpuckett.me/downloads/Allo-1.1.1.zip).
[Upstream source](https://github.com/joshpuckett/allo).

- Android and icon generation: `app/src/main/res/font/allo_variable.ttf`.
- Website: `web/src/lib/assets/fonts/AlloVariable.woff2`.
- Verify from the repository root with `sha256sum -c fonts/SHA256SUMS`.

These fonts remain under the **SIL Open Font License 1.1**, not the repository's
MIT license. Preserve both Josh Puckett's and The Inter Project Authors' notices
in [OFL.txt](OFL.txt). Copies are distributed in Android assets (and displayed
from Settings) and at the website's `fonts/OFL.txt` URL.

Axes: `wght` 100–900 (default 400), `ROND` 0–100 (default 50), `opsz` 9–32
(default 14). The full WOFF2 retains roundness; do not replace it with the smaller
Friendly font, which removes that axis. Obliques are separate static drawings,
not a slant axis, and are not bundled.

Allo covers Latin-script languages and symbols, not all scripts. Keep platform
fallback for other app names and emoji. Widget-provider text and system UI are
not controlled by launcher typography. The generated icon is fixed artwork;
user typography settings must not change it.

When updating Allo, replace both binaries and license copies together, update
the version and checksums here and in the icon generator, and regenerate icons.
