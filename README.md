# klock

A fast, keyboard-driven **password manager for your terminal**, written in Kotlin.

```
              _  ___     ___   ____ _  __
             | |/ / |   / _ \ / ___| |/ /
             | ' /| |  | | | | |   | ' /
             | . \| |__| |_| | |___| . \
             |_|\_\_____\___/ \____|_|\_\
                   Password Manager
```

klock keeps your credentials in an **encrypted local vault** and gives you a
full-screen terminal UI to add, edit, search, and copy entries — no mouse, no
browser, no cloud.

## Demo

<!-- Recorded with asciinema, exported to GIF. Drop the file at media/klock-demo.gif -->

![klock demo](media/klock-demo.gif)

> [!WARNING]
> **klock is early-stage software and has not been independently audited.**
> The only way to install it right now is to [build from source](#build-from-source).
> Try it, break it, file issues — but keep a backup and don't trust it with
> secrets you can't afford to lose yet.

---

## Features

- **Encrypted at rest** — the vault is encrypted with AES-256-GCM, using a key
  derived from your master password via Argon2id. Saves are atomic, so a crash
  mid-write can't corrupt the vault.
- **Terminal UI** built on [tamboui](https://tamboui.dev) — runs in any
  ANSI-capable terminal, no mouse required.
- **Full CRUD** — add, edit, and delete entries (title, username, password,
  remarks, timestamps).
- **Fuzzy search** — press `/` and type to filter by title or username.
- **Copy to clipboard** — press `c` to copy the entry's configured field
  (password or username).
- **Password generator** — press `Ctrl+G` while adding or editing.
- **Idle auto-lock** — the vault re-locks after a configurable period of
  inactivity.
- **Change history** — when you change a password, the previous value is kept
  in an encrypted history log.
- **Diagnostics** — `klock doctor` checks that your setup is intact.

## Quick start

klock is built from source (see [requirements](#build-from-source)):

```bash
git clone https://github.com/<owner>/klock.git
cd klock
./gradlew run
```

On first launch you'll be asked to create a master password. That's it — you're
in.

> On Windows, use `gradlew.bat` in place of `./gradlew`.

## Usage

Running `klock` with no arguments opens the interactive list screen.

**List screen**

| Key         | Action                          |
|-------------|---------------------------------|
| `↑` / `↓`   | Navigate entries                |
| `a`         | Add a new entry                 |
| `e`         | Edit the selected entry         |
| `d`         | Delete the selected entry       |
| `c`         | Copy the selected entry's field |
| `/`         | Fuzzy search (`Esc` clears it)  |
| `Ctrl+C` ×2 | Quit (press twice within 1s)    |

**Add / edit screen**

| Key       | Action                     |
|-----------|----------------------------|
| `↑` / `↓` | Move between fields        |
| `Ctrl+G`  | Generate a strong password |
| `Enter`   | Save                       |
| `Esc`     | Discard and go back        |

**CLI**

| Command        | Description                                   |
|----------------|-----------------------------------------------|
| `klock`        | Launch the interactive UI (default)           |
| `klock init`   | Scaffold `~/.klock` (config, history, themes) |
| `klock doctor` | Validate the vault, history, and config       |

## Configuration

`~/.klock/config.json` is created by `init` with these defaults:

```json
{
  "theme": null,
  "defaultCopyField": "password",
  "autoLockMinutes": 5
}
```

| Field              | Meaning                                                                                                          |
|--------------------|------------------------------------------------------------------------------------------------------------------|
| `theme`            | Theme name — see the [theming guide](src/main/resources/themes/template/THEMING.md) (rendering not wired up yet) |
| `defaultCopyField` | Which field `c` copies — `password` or `username`                                                                |
| `autoLockMinutes`  | Idle minutes before the vault auto-locks                                                                         |

Everything lives under `~/.klock/`:

```
~/.klock/
├── vault.klock          # your encrypted entries      (created on first launch)
├── config.json          # preferences
├── history/
│   └── history.klock    # encrypted change history     (created on first launch)
└── themes/              # reserved for .tcss stylesheets
```

## Theming

klock themes are `.tcss` (Textual CSS) files that live in `~/.klock/themes/`. A
theme sets a handful of color variables — background, accent, borders, list
highlight, and status colors — that the UI reads from. Two themes ship with the
project (`dark`, the default, and `light`), plus a fully-commented `template`
you can copy and tweak. You select one with the `theme` field in `config.json`.

The bundled themes and template live in the repo under
[`src/main/resources/themes/`](src/main/resources/themes/):

- [`dark.tcss`](src/main/resources/themes/dark.tcss) — default (black bg, cyan accent)
- [`light.tcss`](src/main/resources/themes/light.tcss) — white bg, blue accent
- [`template/template.tcss`](src/main/resources/themes/template/template.tcss) — commented starting point

**📖 See [`THEMING.md`](src/main/resources/themes/template/THEMING.md) for the full
guide** — the file format, available colors, selectors, and every theme variable.

> [!NOTE]
> Theme *rendering* isn't wired into the UI yet (see [Roadmap](#roadmap)), and
> `klock init` currently creates an empty `themes/` directory rather than copying
> the bundled files into it. Both land with the theming/install work.

## How it works

Your master password never touches disk. Instead:

1. On setup, klock generates a random 16-byte salt and derives a 256-bit key from
   your password using **Argon2id** (64 MiB, 3 iterations).
2. The vault is serialized to JSON and encrypted with **AES-256-GCM** under a
   fresh 12-byte nonce. GCM's authentication tag means a wrong password (or a
   tampered file) fails to decrypt rather than returning garbage.
3. The salt, nonce, KDF parameters, and ciphertext are written to `vault.klock`.
   Writes go to a temp file and are atomically renamed into place.

Everything is local and offline. There is no telemetry and no network access.

> [!NOTE]
> This is a personal project, not a hardened product. The crypto uses standard,
> well-regarded primitives, but the implementation has not been reviewed by a
> third party. Keep backups of `~/.klock`.

## Build from source

Requirements: JDK 21+ (the Gradle wrapper auto-provisions the JDK 25 toolchain).
The first build fetches tamboui from Sonatype snapshots, so you'll need an
internet connection once.

```bash
# Run directly on the JVM
./gradlew run

# Build a self-contained fat JAR
./gradlew shadowJar
java --enable-native-access=ALL-UNNAMED -jar build/libs/klock-1.0.0-all.jar

# Build a native binary (requires a GraalVM JDK on your PATH)
./gradlew nativeCompile
./build/native/nativeCompile/klock
```

## Roadmap

Planned, but not yet implemented:

- **Theme switching** — the `themes/` folder and `config.theme` field exist,
  along with a [theming guide](src/main/resources/themes/template/THEMING.md) and a
  [starter template](src/main/resources/themes/template/template.tcss); wiring
  `.tcss` stylesheets into the renderer is next.
- **CSV import / export** — bulk-import entries when migrating from another
  manager, and export the vault back out.
- **History browsing** — a screen to view an entry's past passwords (they're
  already recorded).
- **Command Line Interation** — accessing passwords from command line itself using CLI commands
- **In-app settings** — edit config from the UI instead of by hand.
- **Optional encrypted backup/sync**

## Tech stack

- **Kotlin** 2.4 on the JVM (toolchain 25)
- **TUI:** [tamboui](https://tamboui.dev)
- **CLI:** [Clikt](https://ajalt.github.io/clikt/)
- **Crypto:** Bouncy Castle (Argon2id) + JCA (AES-GCM)
- **Build:** Gradle (Kotlin DSL), Shadow, GraalVM native-image

## Contributing

Issues and pull requests are welcome. Please open an issue to discuss larger
changes before starting. Run `./gradlew build` before submitting.

## License

Released under the [MIT License](LICENSE).
