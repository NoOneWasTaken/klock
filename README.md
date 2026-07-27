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
> Try it and file issues, but keep a backup, and don't trust it with secrets you
> can't afford to lose yet.

---

## Features

- **Encrypted at rest.** The vault is encrypted with AES-256-GCM, using a key
  derived from your master password via Argon2id. Saves are atomic, so a crash
  mid-write can't corrupt the vault.
- **Terminal UI** built on [tamboui](https://tamboui.dev). It runs in any
  ANSI-capable terminal down to 40x14. The banner, the footer hints, and the
  add/edit form shrink to fit a small window instead of being cut off.
- **Full CRUD.** Add, edit, and delete entries (title, URL, username, password,
  remarks, timestamps).
- **Fuzzy search.** Press `/` and type to filter by title or username.
- **Copy to clipboard.** Press `c` to copy the entry's configured field, either
  the password or the username. On Linux this needs `wl-clipboard`, `xclip`, or
  `xsel` installed. macOS and Windows use what's already on the system.
- **Command-line lookup.** `klock get <query>` copies a matching password to the
  clipboard without opening the UI.
- **Import from browsers and managers.** Bring in a CSV export from Chrome, Edge,
  Brave, Firefox, Safari, or Bitwarden with `klock import`.
- **Master password hint.** Set an optional reminder during setup that shows on
  the unlock screen.
- **Rebindable action keys.** Change the add, edit, delete, copy, search,
  settings, and help keys from the settings screen or by editing
  `~/.klock/keybinds.properties`. The on-screen hints follow whatever you set.
  Arrows and Tab are fixed, so a broken keybinds file can never leave you unable
  to move around the list.
- **Settings screen.** Press `s` to change the auto-lock timeout and rebind keys
  without leaving the app or restarting it.
- **Key reference.** Press `?` for the full key list, read from your own
  bindings. Useful on a narrow window, where the footer has less room to spell
  them out.
- **Password generator.** Press `Ctrl+G` while adding or editing.
- **Idle auto-lock.** The vault re-locks after a configurable period of
  inactivity.
- **Change history.** When you change a password, the previous value is kept in
  an encrypted history log.
- **Diagnostics.** `klock doctor` checks that your setup is intact.

## Install

### macOS and Linux

```bash
curl -fsSL https://raw.githubusercontent.com/NoOneWasTaken/klock/main/installScripts/install.sh | bash
```

The script downloads the release binary for your machine, installs it to
`/usr/local/bin/klock`, and runs `klock init` to create `~/.klock`. Set
`KLOCK_BIN_DIR` to install somewhere else. If klock was already installed and the
new binary doesn't run, the script puts the old one back before it exits.

Binaries are built for x86_64 Linux, Intel macOS, and Apple Silicon macOS. On
anything else, [build from source](#build-from-source).

On Linux, copying a password needs a clipboard helper on your PATH, and most
distributions don't ship one by default. Install `wl-clipboard` if you're on
Wayland (GNOME, KDE, Sway, Hyprland), or `xclip` or `xsel` on X11. The rest of
klock works without it, and a copy that fails tells you which programs it looked
for. macOS and Windows need nothing extra.

### Windows

Run this in PowerShell as Administrator:

```powershell
irm https://raw.githubusercontent.com/NoOneWasTaken/klock/main/installScripts/install.ps1 | iex
```

It installs to `C:\Program Files\klock`, adds that directory to the machine PATH,
and runs `klock init`. Open a new terminal afterwards, since a PATH change doesn't
reach sessions that are already open.

### Manual download

Each release has a binary per platform on the
[releases page](https://github.com/NoOneWasTaken/klock/releases). Download the one
for your machine, rename it to `klock` (`klock.exe` on Windows), put it on your
PATH, and run `klock init` once before you start.

## First run

On first launch you'll be asked to create a master password, then offered an
optional hint for it. Press `Esc` to skip the hint. After that you're in.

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
| `s`         | Open settings                   |
| `?`         | Show the key list               |
| `Ctrl+C` ×2 | Quit (press twice within 1s)    |

The seven action keys are defaults and can be changed. See
[Keybinds](#keybinds).

**Add / edit screen**

| Key       | Action                     |
|-----------|----------------------------|
| `↑` / `↓` | Move between fields        |
| `Ctrl+G`  | Generate a strong password |
| `Enter`   | Save                       |
| `Esc`     | Discard and go back        |

**Terminal size**

klock needs a window of at least 40x14 and shows a resize prompt below that.
Between there and a full-size terminal the layout gives up decoration before it
gives up anything you need. The ASCII banner drops to a single line when those
rows are wanted elsewhere. The footer hints shorten in stages as the window
narrows, down to `? Help  ctrl+c Quit` at the smallest. The add/edit form
switches from boxed fields to one row per field, so all five stay on screen
rather than some of them scrolling out of view. Press `?` if the footer has gone
too short to tell you what you need. The overlay is drawn over the whole window
rather than the area between the banner and the footer, so the full key list fits
even at 40x14.

**CLI**

| Command                      | Description                                          |
|------------------------------|------------------------------------------------------|
| `klock`                      | Launch the interactive UI (default)                  |
| `klock init`                 | Scaffold `~/.klock` (config, keybinds, history, themes) |
| `klock doctor`               | Validate the vault, history, config, and keybinds    |
| `klock get <query>`          | Copy a matching entry's password to the clipboard    |
| `klock import <source> <file>` | Import passwords from a browser or manager CSV export |
| `klock --version`            | Print the version and exit                           |

`klock get` and `klock import` prompt for your master password, with the input
hidden. There is deliberately no flag for passing it in: an option would land in
your shell history and in the process arguments, where any other user on the
machine can read it. Both commands run their checks first and only prompt once
they have something to unlock.

**`klock get <query>`** fuzzy-matches the query against each entry's title,
username, URL, and remarks. One match copies straight to the clipboard; several
matches open a picker so you can choose. The password is only ever copied, never
printed.

**`klock import <source> <file>`** reads a CSV export and adds the entries through
the vault, skipping anything that already exists. Supported sources:

| Source                                     | Where the CSV comes from                       |
|--------------------------------------------|------------------------------------------------|
| `chrome`, `edge`, `brave`, `chromium`      | Chromium password manager export               |
| `firefox`                                  | Firefox `about:logins` export                  |
| `safari`                                   | Safari / iCloud Keychain export                |
| `bitwarden`                                | Bitwarden `.csv` export (login items only)     |

1Password is recognized but not parsed yet, so `klock import 1password` reports
that and exits.

> [!WARNING]
> Give `import` the right `<source>` for the file. The importers read columns by
> name and don't check that the header belongs to the format you named, so
> `klock import safari chrome-export.csv` won't fail. It will add one entry per
> row with an empty password. There's no confirmation step and no undo, so the
> junk lands in the vault and you delete it by hand.

## Unlocking

If you set a master password hint during setup, the unlock screen shows it as
`[HIDDEN]`; press `Ctrl+F` to reveal it. The hint is stored unencrypted in
`config.json` so it can be read before the vault opens, so treat it as a nudge
rather than somewhere to keep the password itself.

## Keybinds

The seven action keys on the list screen are rebindable, either from the Keybinds
section of the settings screen or by editing the file yourself. `klock init`
writes `~/.klock/keybinds.properties` with the defaults spelled out:

```properties
# Format: action=char:<decimal code point>, or action=none to leave it unbound.
# Anything after a '#' is a comment.
search=char:47          # /
addEntry=char:97        # a
editEntry=char:101      # e
openSettings=char:115   # s
copyPassword=char:99    # c
deleteEntry=char:100    # d
help=char:63            # ?
```

Delete a line to put that action back on its default, so an empty or missing file
leaves everything as it is. Write `none` instead of a code to leave an action
with no key at all. The footer along the bottom of the list screen reads from the
same bindings, so the hints show whatever you configured.

Rebinding from the settings screen rewrites the whole file, which means your own
comments in it are lost. Edit the file directly if you want to keep them.

Unknown action names, malformed bindings, and codes outside printable ASCII
(32-126) are reported and skipped, leaving that action on its default. The range
is what keeps the reserved keys reserved: bind `char:9` and you'd have written a
line that loads fine and then never fires, because Tab is decoded as movement
long before the keymap is consulted.

If two actions end up on the same key, the one named later in the file keeps it,
and the other is left with no key at all and shows a `-` in the footer. Rebinding
from the settings screen does the same thing up front: it takes the key off
whichever action was holding it, tells you which one that was, and records it as
`none`.

Two actions are exempt from that when the rebind comes from the settings screen:
settings itself and help. Unbinding either one from inside the app leaves you no
way back to the screen that would undo it. So rather than being dropped, they take
over the key the action you just moved has given up. If that action had no key to
give, the rebind is refused and nothing is written. Setting either to `none` by
hand still works, since at that point you already have the file open.

Run `klock doctor` after editing the file. It lists everything klock rejected and
fails if there's anything to report. klock also prints the same list on startup,
but the TUI switches to the alternate screen immediately afterward and wipes it,
so in practice `doctor` is the only place you'll actually read it.

Movement is not rebindable. Arrows, Tab, and Shift+Tab are decoded before the
keymap ever sees them, and naming one of them (`moveUp`, `nextField`, and so on)
in the file gets you a warning rather than a new binding. The same goes for
`Enter`, `Esc`, `Ctrl+C`, `Ctrl+G`, and `Ctrl+F`, which stay hardcoded in the
screens that use them.

## Configuration

`~/.klock/config.json` is created by `init` with these defaults:

```json
{
  "theme": null,
  "defaultCopyField": "password",
  "autoLockMinutes": 5,
  "masterPasswordHint": null
}
```

| Field                | Meaning                                                                                                            |
|----------------------|--------------------------------------------------------------------------------------------------------------------|
| `theme`              | Theme name. See the [theming guide](src/main/resources/themes/template/THEMING.md). Rendering is not wired up yet. |
| `defaultCopyField`   | Which field `c` copies (`password` or `username`)                                                                  |
| `autoLockMinutes`    | Idle minutes before the vault auto-locks. The settings screen cycles 1, 3, 5, 10, 15, 30, plus your value if it differs. |
| `masterPasswordHint` | Optional reminder shown on the unlock screen. Stored in the clear, so don't put the password here.                |

Everything lives under `~/.klock/`:

```
~/.klock/
├── vault.klock          # your encrypted entries      (created on first launch)
├── config.json          # preferences
├── keybinds.properties  # action key bindings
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
  you. A timed auto-clear isn't really achievable here: klock can only overwrite
  the clipboard while it's running, so a killed terminal leaves the password in
  place, and clipboard managers that keep history hold onto it regardless. That's
  why it isn't planned.
- **Auto-lock is idle-based only.** The vault re-locks after `autoLockMinutes` of
  inactivity, but it can't lock on events it doesn't see. Closing the terminal
  window kills the process without a lock step.
- **No CSV export.** `klock import` brings a vault in, but there's no matching
  export yet, so there's no supported path for bulk-moving your vault back out to
  another manager.
- **Import trusts the source you name.** Point it at a CSV from a different
  manager and it imports garbage rather than refusing. See the warning under
  [Usage](#usage).
- **Search covers less in the UI than on the CLI.** The list screen's `/` filter
  matches title and username, while `klock get` also matches URL and remarks. A
  domain that finds an entry from the shell may find nothing in the UI.
- **Not audited.** See the note under [How it works](#how-it-works).

## Build from source

Requirements: JDK 21+ (the Gradle wrapper auto-provisions the JDK 25 toolchain).
The first build fetches tamboui from Sonatype snapshots, so you'll need an
internet connection once.

```bash
git clone https://github.com/NoOneWasTaken/klock.git
cd klock

# Run directly on the JVM
./gradlew run

# Build a self-contained fat JAR
./gradlew shadowJar
java --enable-native-access=ALL-UNNAMED -jar build/libs/klock-1.0.1-all.jar

# Build a native binary (requires a GraalVM JDK on your PATH)
./gradlew nativeCompile
./build/native/nativeCompile/klock
```

On Windows, use `gradlew.bat` in place of `./gradlew`. A build you run yourself
doesn't go through the installer, so run `klock init` once before first use.

## Roadmap

Nothing below is finished yet. Items are listed roughly in the order they're
likely to land.

### Up next

- **The rest of the settings screen.** Auto-lock and keybinds can be set from the
  UI now. `defaultCopyField` and the theme are still file-only, and the Security
  section is a placeholder for changing the master password.
- **1Password import.** Extend `klock import` to read 1Password's CSV export; the
  other browsers and Bitwarden already work.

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
- **Password strength meter** on the add/edit screen.
- **CSV export**, to get your data back out.
- **Optional encrypted backup and sync.**
- **Browser extension** for web autofill.

## Tech stack

- Kotlin 2.4 on the JVM (toolchain 25)
- TUI: [tamboui](https://tamboui.dev)
- CLI: [Clikt](https://ajalt.github.io/clikt/) + [Mordant](https://github.com/ajalt/mordant) for interactive prompts
- Crypto: Bouncy Castle (Argon2id) + JCA (AES-GCM)
- CSV import parsing: [kotlin-csv](https://github.com/jsoizo/kotlin-csv)
- Build: Gradle (Kotlin DSL), Shadow, GraalVM native-image

## Contributing

Issues and pull requests are welcome. Please open an issue to discuss larger
changes before starting. Run `./gradlew build` before submitting.

## License

Released under the [MIT License](LICENSE).
