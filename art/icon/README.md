<!-- SPDX-License-Identifier: GPL-3.0-or-later -->
# App icon

`pockethop-icon.svg` is the master (108 x 108 grid). The icon is a white rabbit looking out of an orange pocket (`#FB923C`) on a near-black background (`#15171C`). The tip of the ear on the right is folded in, and only that part is blue (`#38BDF8`), like the folded corner of a file. Keep the thin dark gap around the blue part: without it the ear looks painted, not folded.

| File | What |
|---|---|
| `pockethop-icon.svg` | Master |
| `pockethop-icon-tile.svg` | The same picture on a rounded tile |
| `pockethop-icon-512.png` | The tile, 512 px, for download pages and app stores |
| `app/src/main/res/mipmap-*/ic_launcher.png` | Android 7.1 and older: the tile. mdpi 48, hdpi 72, xhdpi 96, xxhdpi 144, xxxhdpi 192 px |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | Android 8.0 and newer: adaptive icon |
| `app/src/main/res/drawable-v26/ic_launcher_foreground.xml` | Adaptive icon foreground: the same paths as the master, not scaled |
| `app/src/main/res/values/ic_launcher_background.xml` | Adaptive icon background: `#15171C` |
| `app/src/main/res/drawable-v26/ic_launcher_monochrome.xml` | Themed icon layer (Android 13 and newer): the same picture in one colour, with a wider gap around the ear tip |
| `app/src/main/res/drawable-v21/ic_stat_pockethop.xml` | Notification icon (Android 5.0 and newer) |
| `old/` | Earlier icons, kept for the record |

## Changing the icon

Change the master first, copy its paths into `ic_launcher_foreground.xml`, then render the tile large and scale it down to every size in the table.
