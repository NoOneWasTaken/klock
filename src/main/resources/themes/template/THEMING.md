# Klock Theming

Klock uses `.tcss` (TamboUI CSS) files for theming — stored in `~/.klock/themes/`.

## Quick Start

1. Copy `template.tcss` from `~/.klock/themes/` to a new file:
   ```
   cp ~/.klock/themes/template.tcss ~/.klock/themes/mytheme.tcss
   ```

2. Edit the color variables at the top of the file.

3. Set your theme in `~/.klock/config.json`:
   ```json
   { "theme": "mytheme" }
   ```

4. Restart Klock.

---

## File Format

`.tcss` files are a CSS dialect designed for terminal UIs.

### Variables

Define reusable color values with `$`:
```css
$accent: cyan;
$border-default: dark-gray;

Panel {
    border-color: $border-default;
}
Panel:focus {
    border-color: $accent;
}
```

### Available Color Names

| Standard   | Bright         |
|------------|----------------|
| `black`    | —              |
| `red`      | `bright-red`   |
| `green`    | `bright-green` |
| `yellow`   | `bright-yellow`|
| `blue`     | `bright-blue`  |
| `magenta`  | `bright-magenta`|
| `cyan`     | `bright-cyan`  |
| `white`    | `bright-white` |
| `gray`     | —              |
| `dark-gray`| —              |

Hex colors are also supported: `#ff5500`

### Selectors

```css
/* Type selector — all panels */
Panel { border-type: rounded; }

/* Pseudo-class — focused state */
Panel:focus { border-color: cyan; }

/* Class selector — apply with .addClass("primary") in code */
.primary { color: cyan; text-style: bold; }

/* Child component — selected list item */
ListElement-item:selected { background: blue; }
```

### Style Properties

| Property       | Values                                        |
|----------------|-----------------------------------------------|
| `color`        | Named color, hex (`#rrggbb`)                  |
| `background`   | Named color, hex                              |
| `text-style`   | `bold`, `dim`, `italic`, `underlined`, `reversed` |
| `border-type`  | `plain`, `rounded`, `double`, `thick`         |
| `border-color` | Named color, hex                              |
| `padding`      | Single value or `top right bottom left`       |
| `text-align`   | `left`, `center`, `right`                     |

---

## Theme Variables Reference

| Variable          | What it controls                        |
|-------------------|-----------------------------------------|
| `$bg-primary`     | Main terminal background                |
| `$fg-primary`     | Default text color                      |
| `$accent`         | Borders, highlights, header text        |
| `$border-default` | Unfocused panel borders                 |
| `$border-focused` | Focused panel borders                   |
| `$highlight-bg`   | Selected list item background           |
| `$highlight-fg`   | Selected list item text                 |
| `$warning`        | Warning messages                        |
| `$error`          | Error messages                          |
| `$success`        | Success messages                        |
| `$muted`          | Secondary/hint text                     |

---

## Bundled Themes

| File          | Description                      |
|---------------|----------------------------------|
| `dark.tcss`   | Default — black bg, cyan accent  |
| `light.tcss`  | White bg, blue accent            |
| `template.tcss` | Commented template to start from |

---

## Notes

- Missing or invalid color values fall back to the dark theme
- Partial theme files are valid — only override what you need
- Theme files are plain text — safe to version control and share
- The `template.tcss` file has inline comments explaining every variable
