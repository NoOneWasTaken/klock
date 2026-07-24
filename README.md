# klock

A fast, keyboard-driven password manager for your terminal, written in Kotlin.

```
              _  ___     ___   ____ _  __
             | |/ / |   / _ \ / ___| |/ /
             | ' /| |  | | | | |   | ' /
             | . \| |__| |_| | |___| . \
             |_|\_\_____\___/ \____|_|\_\
                   Password Manager
```

klock keeps your credentials in an encrypted local vault and gives you a
full-screen terminal UI to add, edit, search, and copy entries. There's no
browser and no cloud account, and you never need to reach for the mouse.

## Demo

<!-- Recorded with asciinema, exported to GIF. Drop the file at media/klock-demo.gif -->

![klock demo](media/klock-demo.gif)

> [!WARNING]
> **klock is early-stage software and has not been independently audited.**
> The only way to install it right now is to [build from source](#build-from-source).
> Try it and file issues, but keep a backup, and don't trust it with secrets you
> can't afford to lose yet.

---

## Features

- **Encrypted at rest.** The vault is encrypted with AES-256-GCM, using a key
  derived from your master password via Argon2id. Saves are atomic, so a crash
  mid-write can't corrupt the vault.
- **Terminal UI** built on [tamboui](https://tamboui.dev). It runs in any
  ANSI-capable terminal.
- **Full CRUD.** Add, edit, and delete entries (title, username, password,
  remarks, timestamps).
- **Fuzzy search.** Press `/` and type to filter by title or username.
- **Copy to clipboard.** Press `c` to copy the entry's configured field, either
  the password or the username.
- **Password generator.** Press `Ctrl+G` while adding or editing.
- **Idle auto-lock.** The vault re-locks after a configurable period of
  inactivity.
- **Change history.** When you change a password, the previous value is kept in
  an encrypted history log.
- **Diagnostics.** `klock doctor` checks that your setup is intact.

## Quick start

For now, building from source is the only way to get klock (see
[requirements](#build-from-source)). Install scripts and prebuilt binaries for
each platform arrive with the v1 release.

```bash
git clone https://github.com/<owner>/klock.git
cd klock
./gradlew run
```

On first launch you'll be asked to create a master password. After that you're in.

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

| Field              | Meaning                                                                                                            |
|--------------------|--------------------------------------------------------------------------------------------------------------------|
| `theme`            | Theme name. See the [theming guide](src/main/resources/themes/template/THEMING.md). Rendering is not wired up yet. |
| `defaultCopyField` | Which field `c` copies (`password` or `username`)                                                                  |
| `autoLockMinutes`  | Idle minutes before the vault auto-locks                                                                           |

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
theme sets a handful of color variables that the UI reads from: background,
accent, borders, list highlight, and status colors. Two themes ship with the
project, `dark` (the default) and `light`, plus a commented `template` you can
copy and tweak. You select one with the `theme` field in `config.json`.

The bundled themes and template live in the repo under
[`src/main/resources/themes/`](src/main/resources/themes/):

- [`dark.tcss`](src/main/resources/themes/dark.tcss) is the default, with a black
  background and cyan accent.
- [`light.tcss`](src/main/resources/themes/light.tcss) uses a white background and
  blue accent.
- [`template/template.tcss`](src/main/resources/themes/template/template.tcss) is a
  commented starting point for writing your own.

See [`THEMING.md`](src/main/resources/themes/template/THEMING.md) for the full
guide: the file format, available colors, selectors, and every theme variable.

> [!NOTE]
> Theme *rendering* isn't wired into the UI yet (see [Roadmap](#roadmap)), and
> `klock init` currently creates an empty `themes/` directory rather than copying
> the bundled files into it. Both land with the theming and install work.

## How it works

Your master password never touches disk. Instead:

1. On setup, klock generates a random 16-byte salt and derives a 256-bit key from
   your password using Argon2id (64 MiB, 3 iterations).
2. The vault is serialized to JSON and encrypted with AES-256-GCM under a fresh
   12-byte nonce. GCM's authentication tag means a wrong password (or a tampered
   file) fails to decrypt rather than returning garbage.
3. The salt, nonce, KDF parameters, and ciphertext are written to `vault.klock`.
   Writes go to a temp file and are atomically renamed into place.

Everything is local and offline. There is no telemetry and no network access.

> [!NOTE]
> This is a personal project, not a hardened product. The crypto uses standard,
> well-regarded primitives, but the implementation has not been reviewed by a
> third party. Keep backups of `~/.klock`.

## Known limitations

- **The clipboard is never cleared.** When you press `c`, the password is copied
  to your system clipboard and stays there. klock does not clear it, on a timer
  or otherwise. The "✓ copied to clipboard" message disappears after two seconds,
  but that's only the on-screen notice; the clipboard itself is untouched. The
  password stays readable by any app that can see the clipboard, and it survives
  klock quitting, the vault auto-locking, and the terminal closing, until
  something else overwrites it. Clear it yourself after use if that matters to
  you. Timed auto-clear is on the [roadmap](#roadmap).
- **Auto-lock is idle-based only.** The vault re-locks after `autoLockMinutes` of
  inactivity, but it can't lock on events it doesn't see. Closing the terminal
  window kills the process without a lock step.
- **No CSV export.** Entries can only be read through the TUI right now, so
  there's no supported path for bulk-moving your vault to another manager.
- **Not audited.** See the note under [How it works](#how-it-works).

## Build from source

Requirements: JDK 21+ (the Gradle wrapper auto-provisions the JDK 25 toolchain).
The first build fetches tamboui from Sonatype snapshots, so you'll need an
internet connection once.

```bash
# Run directly on the JVM
./gradlew run

# Build a self-contained fat JAR
./gradlew shadowJar
java --enable-native-access=ALL-UNNAMED -jar build/libs/klock-0.8.0-all.jar

# Build a native binary (requires a GraalVM JDK on your PATH)
./gradlew nativeCompile
./build/native/nativeCompile/klock
```

## Roadmap

Nothing below is implemented yet. Items are listed roughly in the order they're
likely to land.

### Up next

- **Password import.** CSV importers for Chrome, Firefox, Bitwarden, and 1Password,
  so you can migrate an existing vault in one command: `klock import <source> <file>`.
- **Custom keybinds.** Rebind the action keys from `config.json` if the defaults
  don't suit your muscle memory. The on-screen key hints will follow whatever you
  configure.
- **Master password hint.** An optional reminder on the unlock screen. It has to be
  readable before the vault opens, so it will be stored unencrypted: a nudge, not a
  place to keep the password.
- **Command-line access.** Read and copy entries from the shell without opening the
  TUI.
- **In-app settings.** Edit config from the UI instead of by hand.

### Later

- **Theme switching.** The `themes/` folder and `config.theme` field exist, along
  with a [theming guide](src/main/resources/themes/template/THEMING.md) and a
  [starter template](src/main/resources/themes/template/template.tcss). Wiring
  `.tcss` stylesheets into the renderer is the remaining work. `klock init` will
  also start copying the bundled themes into `~/.klock/themes/` instead of leaving
  the directory empty.
- **History browsing.** A screen to view an entry's past passwords. Previous
  passwords are already recorded on edit; the UI is the missing piece.
- **Folders and favorites.** Group entries into collections, and pin the ones you
  reach for most to the top of the list.
- **Richer entry types.** First-class SSH keys and recovery codes, with a UI suited
  to each, rather than storing them as ordinary entries.
- **Clipboard auto-clear.** Wipe a copied password from the clipboard after a
  configurable delay. This can only work while klock is running: once the process
  exits, nothing is left to do the clearing.
- **Password strength meter** on the add/edit screen.
- **CSV export**, to get your data back out.
- **Optional encrypted backup and sync.**
- **Browser extension** for web autofill.

## Tech stack

- Kotlin 2.4 on the JVM (toolchain 25)
- TUI: [tamboui](https://tamboui.dev)
- CLI: [Clikt](https://ajalt.github.io/clikt/)
- Crypto: Bouncy Castle (Argon2id) + JCA (AES-GCM)
- Build: Gradle (Kotlin DSL), Shadow, GraalVM native-image

## Contributing

Issues and pull requests are welcome. Please open an issue to discuss larger
changes before starting. Run `./gradlew build` before submitting.

## License

Released under the [MIT License](LICENSE).
