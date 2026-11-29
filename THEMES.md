# Themes

Aurelia ships ten built-in palettes. Each one provides a complete Material 3
`ColorScheme`, so no screen hard-codes a colour. The definitions live in
`app/src/main/java/com/aurelia/study/theme/AppTheme.kt`.

| Theme | Mode | Palette inspiration |
|---|---|---|
| **Obsidian** | Dark | Obsidian's charcoal surfaces, lavender `#7C3AED`/`#A78BFA` brand accent and amber highlight |
| **Midnight Aurora** | Dark | Northern-lights palette: deep night blue `#0A1A40`, aurora green `#39FF8B`, electric mint `#7FFFD4`, cosmic violet `#8A2BE2`, glacier white `#E8F4FF` |
| **Catppuccin Mocha** | Dark | Catppuccin Mocha: base `#1E1E2E`, text `#CDD6F4`, mauve `#CBA6F7`, blue `#89B4FA`, green `#A6E3A1` |
| **Dracula** | Dark | Dracula: background `#282A36`, purple `#BD93F9`, cyan `#8BE9FD`, pink `#FF79C6` |
| **Gruvbox Dark** | Dark | Gruvbox: `#282828` base, orange `#FE8019`, green `#B8BB26`, yellow `#FABD2F`, foreground `#EBDBB2` |
| **Parchment** | Light | Warm reading palette: background `#FAF7F2`, text `#3A3A3A`, terracotta `#C08457`, sage `#6B7C5D` |
| **Morning Mist** | Light | Calm sky pastel: `#F3F8FF` background, `#1E293B` text, `#93C5FD` accent |
| **Catppuccin Latte** | Light | Catppuccin Latte: base `#EFF1F5`, text `#4C4F69`, blue `#1E66F5`, mauve `#8839EF`, teal `#179299` |
| **Sage Study** | Light | Calm olive productivity palette: `#FAFAF7` background, sage `#6B7C5D` |
| **Old Library** | Light | Light academia: "Quiet Parchment" `#F4EBDD`, ink `#2E2A25`, antique brass `#C7B089` |

## Research sources

The palettes above were adapted from publicly published colour references:

- [Obsidian brand colours](https://www.colorpalettegenerator.ai/brands/obsidian) and [Obsidian dark-mode colour system](https://blakecrosley.com/guides/design/obsidian)
- [Aurora Borealis palette and hex codes](https://coloracci.ai/blog/aurora-borealis-color-palette) and [Midnight Aurora gradient](https://www.schemecolor.com/midnight-aurora.php)
- [Catppuccin hex chart (all four flavours)](https://petitkeycaps.com/blogs/all-blogs/catppuccin-hex-palette) and [Latte palette](https://petitkeycaps.com/blogs/all-blogs/catppuccin-latte)
- [Dracula theme overview](https://notes-automate.com/posts/best-obsidian-themes-for-dark-mode-2026)
- [Gruvbox palettes and hex codes](https://gruvbox.org/gruvbox-color-palettes-hex-codes)
- [Light academia palette ideas](https://www.media.io/color-palette/light-academia-color-palette.html) and [eye-strain-reducing light palettes](https://enigmaeasel.com/color-palettes-that-reduce-eye-strain)

## How selection works

`ThemePreferences` stores the chosen theme id in DataStore. `ThemeViewModel`
exposes it as a `StateFlow`, and `AureliaTheme` applies it to `MaterialTheme`.
The picker screen lives inside `AureliaTheme`, so switching a palette
recolours the picker itself immediately as a live preview.
