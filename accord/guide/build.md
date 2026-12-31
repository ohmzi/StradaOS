# Build and test

## The app

JDK 17 or newer and the Android SDK, platform 35. From the repo's root:

```bash
./gradlew assembleAccord
```

The file is `app/build/outputs/apk/accord/StradaOS-Accord.apk`, unsigned. To sign it, set these before building:

| Variable | What it is |
|---|---|
| `ACCORD_KEYSTORE` | Path of your keystore |
| `ACCORD_KEYSTORE_PASSWORD` | Its password |
| `ACCORD_KEY_ALIAS` | The key's name, `accord` if left out |

A build signed with your key does not install over a downloaded one: Android asks to uninstall that first, which erases its trips.

`assembleDebug` makes the original's test version, with hooks for the tests. It is a separate app too.

| | Accord build | Original's normal build |
|---|---|---|
| Package | `com.stradaos.launcher.accord` | `com.stradaos.launcher` |
| Car data | On by itself with CAN type 21 | Off until you turn it on |
| Updates | Links to this fork's main page | Looks at the original's Releases |
| Paid themes | Locked, same as the original | Locked |

## Tests

Plain Java, no stereo needed. From the repo's root, with `ANDROID_JAR` set to the SDK's `android.jar`:

```bash
accord/tests/run.sh
```

| Test | Checks |
|---|---|
| `ArrivalTest` | When the arrival summary appears |
| `ClimaTest` | Climate messages |
| `ExtrasTest` | Door warning, fuel check, usual places, route files, year numbers |
| `GoogleNavTest` | Reading Google Maps guidance |
| `TurnTest` | Steering angle |
| `AddressTest` | Typed addresses. By hand only: it needs a `.map` file, a latitude, a longitude and searches |

The power flow and trip tests need recorded drives, which are private, so they are not here.

## CAN Probe

```bash
cd accord/canprobe && SDK_BT=<build-tools folder> SDK_JAR=<android.jar> ./build.sh
```

## Other tools

- `accord/car3d/`: `python shape.py out` builds the 3D car (numpy, scipy, scikit-image, matplotlib, Pillow). Copy `out/*` and the shaders to `app/src/main/assets/car/`
- `accord/limits/`: `python limits.py state.osm.pbf limits-name.bin` builds a speed limit file. Put it in `app/src/main/assets/limits/`, or in the stereo's Downloads
- `accord/clima-air/`: `bake.py` makes the moving air of the climate pop-up

## Getting changes from the original

```bash
git fetch https://github.com/lordnordic-debug/StradaOS main
git merge FETCH_HEAD
```

The original `README.md` is never edited here, so it does not conflict. GitHub shows `.github/README.md` as the main page.
