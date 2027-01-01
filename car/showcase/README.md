# The live demo

A working copy of the home screen that runs in a browser. It stands on its own: plain files, no build step, no tracking, no data from
the car or its owner. The map, places, songs and numbers are samples.

Now at: https://stradaos.ohmz.cloud

## Put it on your server

With Docker, from this folder:

```bash
docker compose up -d --build
```

It answers on http://localhost:7874, on this machine only; a tunnel or proxy puts it online. After a change, run the same command again.
Without Docker, copy `site/` to any web server, and `previews/` inside it if you use the README pictures elsewhere.

To move it, point the README buttons, the link preview and the embed code at the new address:

```bash
./set-url.sh https://demo.example.com
```

The page opens with one whole drive, from the welcome to the mpg of the trip. A link can open a feature directly: add `#limit`, `#replay`, `#fuel` and so on.

## Show a feature somewhere else

**GitHub README.** GitHub does not run scripts or frames in a README, so use the moving picture and link it to the live feature:

```md
[![Speed limit](https://stradaos.ohmz.cloud/previews/limit.webp)](https://stradaos.ohmz.cloud/#limit)
```

**GitHub Pages, or any web page.** The feature itself, live and touchable:

```html
<script src="https://stradaos.ohmz.cloud/embed.js" async></script>
<stradaos-demo feature="limit" controls></stradaos-demo>
```

Leave out `controls` to show only the screen. It plays in a loop until somebody touches it, and sets its own height. Without the script, use
a frame: `<iframe src="https://stradaos.ohmz.cloud/?embed#limit" allow="fullscreen"></iframe>`.

To show another feature, change its name in either one. Features: `drive` (one whole drive) `power` `limit` `doorwarn` `battery` `doors`
`lights` `seats` `climate` `search` `smart` `fuel` `arrival` `replay` `trips` `year` `music` `volume` `welcome` `yours`.

## Files

| File | What it does |
|---|---|
| `site/demo.js` | The list of features: texts, the scene each one plays, and its controls. Start here to add one |
| `site/features.js` | Panels: search, fuel check, warnings, replay, trips, year |
| `site/climate.js`, `volume.js` | The climate and volume pop-ups, drawn live with the measures of the app's `ClimaView` and `VolumeView` |
| `site/cabin.js` | What both share: colors, the dash, the steering wheel, and how a card comes and goes |
| `site/air/` | The moving air, the same files as the app's `assets/clima/`. Made by `car/clima-air/bake.py` |
| `site/engine.js`, `flat.js`, `icons-map.js` | Home screen, the flat car, icons and the made-up map |
| `site/car3d.js`, `car-data.js` | The 3D car |
| `site/page.js`, `style.css` | The page around the screen, the strip of the whole drive, and the small version used inside other pages |
| `site/road.js` | The dusk road over the dashboard. It passes at the speed of the demo car |
| `site/sound.js` | The sounds: doors, indicators, road, engine, chimes and the song. All made in the browser from what the demo car is doing; there are no sound files. `tools/sounds.js` writes the same ones as files for the app |
| `site/embed.js` | The `<stradaos-demo>` tag for other pages |
| `site/thumb/` | Tile pictures and their moving versions |
| `tools/` | Makes the pictures and the 3D car's file. Not part of the site |
| `previews/`, `buttons/` | Used by the main page, `.github/README.md`. The previews are also served at `/previews/` |

It loads nothing from other sites; the fonts are in `site/font/`, both under the SIL Open Font License: Roboto for the
stereo screen, and Overpass, drawn from road sign letters, for the page. The 3D car and the
steering wheel carry a plain ring instead of a car maker's badge.

## Make the pictures again

After a change that alters how a feature looks. Needs Python, Node with Playwright, and ffmpeg:

```bash
(cd site && python3 -m http.server 8126 --bind 127.0.0.1) &
node tools/pictures.js preview limit
node tools/pictures.js thumb limit
```

`tools/pictures.js` also makes `hero.webp` and `og.jpg`; the notes are at its top. For the 3D car, from the `car` folder:

```bash
python car3d/shape.py /tmp/car && python showcase/tools/car-data.py /tmp/car
```
