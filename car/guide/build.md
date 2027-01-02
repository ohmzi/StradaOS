# Build and test

Development happens here. Work on a branch and open a pull request to `main` of this fork, not to the original.

- **Only listen.** Never call the CAN service's write functions
- **Never commit signing keys or recorded drives.** This repo is public. `car/.gitignore` catches the usual names
- **Say where something was tested:** in the car, in an emulator, or only simulated. Guesses are marked as guesses
- New CAN bytes go in [can-box.md](can-box.md), under their box type
- **Any car.** Show what the data says and hide what is missing. Nothing should assume one car maker

## The app

JDK 17 or newer and the Android SDK, platform 35. From the repo's root:

```bash
./gradlew assembleCar
```

The file is `app/build/outputs/apk/car/StradaOS-Car.apk`, unsigned. To sign it, set these before building:

| Variable | What it is |
|---|---|
| `CAR_KEYSTORE` | Path of your keystore |
| `CAR_KEYSTORE_PASSWORD` | Its password |
| `CAR_KEY_ALIAS` | The key's name, `accord` if left out |

A build signed with your key does not install over a downloaded one: Android asks to uninstall that first, which erases its trips.

`assembleDebug` makes the original's test version, with hooks for the tests. It is a separate app too. Add `-PcarUi` to test this fork's
layout with the same hooks: its package is `com.stradaos.launcher.car.debug`.

| | This fork's build | Original's normal build |
|---|---|---|
| Package | `com.stradaos.launcher.car` | `com.stradaos.launcher` |
| Car data | On by itself with CAN type 21 | Off until you turn it on |
| Updates | Compares with `car/download/version.json` on this fork's `main` | Looks at the original's Releases |
| Paid themes | Locked, same as the original | Locked |

## Tests

Plain Java, no stereo needed. From the repo's root, with `ANDROID_JAR` set to the SDK's `android.jar`:

```bash
car/tests/run.sh
```

| Test | Checks |
|---|---|
| `ArrivalTest` | When the arrival summary appears |
| `ClimaTest` | Climate messages |
| `ExtrasTest` | Door warning, fuel check, usual places, route files, year numbers |
| `GoogleNavTest` | Reading Google Maps guidance |
| `TurnTest` | Steering angle |
| `CuesTest` | When doors and Google Maps turns make a sound |
| `VolumeTest` | What the volume message means, and that the card covers the factory popup |
| `NetFailTest` | What is said when the internet fails, and when it is tried again |
| `VehicleTest` | Hybrid or gas, car maker, gas-only view, trips without a CAN box |
| `AddressTest` | Typed addresses. By hand only: it needs a `.map` file, a latitude, a longitude and searches |

`MtcTest` and the power flow and trip tests need recorded drives, which are private. See below.

## CAN Probe

```bash
SDK_BT=<build-tools folder> SDK_JAR=<android.jar> car/canprobe/build.sh
```

It runs the probe's own tests first. The [driver assistance](test-sensing.md) and [hybrid battery](test-battery.md) parts have their own guides.

## Emulator

`car/replay-app/` stands in for the CAN box and plays a drive, with simulated GPS. **Never install it on a stereo.** The drive it plays is made up, by `sample.py`:

```bash
SDK_BT=<build-tools folder> SDK_JAR=<android.jar> car/replay-app/build.sh
```

`DRIVE=<file>` plays a recording instead. That APK holds the recording, so do not share it. The `assembleDebug` build can jump to a screen:

```bash
adb shell am start -n com.stradaos.launcher.debug/com.stradaos.launcher.Main --es prueba llegada-demo
```

`entrada` plays the arrival of the chosen car, and `entrada:3000` holds it still at 3 seconds.

## What stays private

The maintainer keeps a private repo with the signing keys and the recorded drives. Nothing above needs it. With it beside this one:

```bash
export STRADAOS_PRIVATE=../accord-stradaos
```

| With `STRADAOS_PRIVATE` | It adds |
|---|---|
| `car/tests/run.sh` | The tests against recorded drives: messages, power flow, motion, trips |
| `car/canprobe/build.sh` | The recorded drives in its test, and the signature of the downloads |

To make the download, from this repo's root:

```bash
K=$(realpath $STRADAOS_PRIVATE)/signing
CAR_KEYSTORE=$K/accord-release.keystore CAR_KEYSTORE_PASSWORD=$(cat $K/accord-release.password) ./gradlew assembleCar
```

Then `ANDROID_HOME=<sdk> car/release.sh`: it copies the APK to `car/download/` and writes `SHA256SUMS.txt` and `version.json` there. Commit them
together: **Check for updates** in the app reads `version.json`, and `car/tests/run.sh` fails when it does not match the APK.

## Other tools

- `car/showcase/tools/sounds.js`: writes the app's sounds (`app/src/main/assets/sound/`) from the demo's `sound.js`
- `car/car3d/`: builds the 3D cars (numpy, scipy, scikit-image, matplotlib, Pillow). `python shape.py out` is the sedan, `python suv.py out` the SUV, and both use `kit.py`. `out` must exist
  - Copy the sedan to `app/src/main/assets/car/`, the SUV to `assets/car/suv/`, and `car.frag` and `car.vert` to `assets/car/`
  - `fit.json` holds what is different in each car: wheels, hinges, lamp glow and the measures the shader needs
  - `relief.png` is only in the SUV: small depth that the mesh is too coarse for, such as gaps, grille cells and glass edges. Red and green are the slope, blue is how dark it is in there
  - The lamps of both cars are worked out in `car.frag`, from outlines in `fit.json`
  - `split.py` runs at the end of both: it sorts the triangles so that the lamps are worked out only on the lamps, and edges are cut only at the edges. `car.frag` is built in four shares for that (`PLAIN`, `CUT`, `REST` and whole). `CarGl` and `view.js` draw them the same way
  - then `lighter.py` (`pip install meshoptimizer`) adds a copy of the parts with about a fifth of the triangles, for while the car moves. At rest the whole car is drawn
  - To see how fast it is on a device: `adb logcat -s StradaCar3D StradaLlegada` and `adb shell dumpsys gfxinfo com.stradaos.launcher.car`. Emulators draw in software and say nothing about smoothness
  - `BADGE=<script>` draws a maker's emblem from a script kept out of this repo. Rename the result to `paint-<name>.png` and `trim-<name>.png`
  - After a change in a car, `node car/car3d/portraits.js` (Playwright) makes the pictures in Settings again: `app/src/main/assets/car/pics/`
  - To look at one: serve the folder and open a page that loads `view.js`, with `?car=<folder>/`
- `car/arrive/`: makes the two scenes in which the chosen car drives in (numpy, scipy, Pillow). `build.sh` writes the places to `scene/` and the sound into the app. `film.sh <folder>` then films them into the app (Playwright, ffmpeg, about 10 minutes): `app/src/main/assets/arrive/`
  - `lot.py` and `desert.py` are the places, `lot_track.py` and `desert_track.py` the driving, `sound.py` the sound. The SUV's is built on free recordings in `sounds/` ([credits](../arrive/sounds/CREDITS.md)) by `real.py`; the rest is code. Made again, it comes out the same but for small random details. The track holds 60 moments a second of the car, the wheels, the camera, the dust and the fade
  - The drawing is `scene/gl/`, plus the car's own `car.frag` with `WORLD` defined, in a browser (`stage.js`). After a change to a 3D car, run `film.sh` again, or the film shows the old one
  - Each film picture holds three drawings: the scene with a gray car, how much the paint colour adds at each point, and how solid each point is (`film.js`). `CarFilm` puts them together, so one film does for every colour. There is one film with and one without the Honda emblem
  - `adb logcat -s StradaLlegada` says how long the film took to open, how many pictures were shown and lost, and the longest gap. In the emulator the video decoder is far too slow to play it; hold it still with `entrada:<ms>`
  - To look without a device: `node shot.js lot 960 360 out.jpg 3 1 3 5` for pictures, `video.js` for a film
- `car/limits/`: `python limits.py state.osm.pbf limits-name.bin` builds a speed limit file. Put it in `app/src/main/assets/limits/`, or in the stereo's Downloads
- `car/clima-air/`: `bake.py` makes the moving air of the climate pop-up
- `car/mockups/`: early moving drafts of the home screen and the car card. Open `index.html` in a browser

## Getting changes from the original

```bash
git fetch https://github.com/lordnordic-debug/StradaOS main
git merge FETCH_HEAD
```

The original `README.md` is never edited here, so it does not conflict. GitHub shows `.github/README.md` as the main page.
