# How each feature works

Source files are in [`app/src/main/java/com/stradaos/launcher/`](../../app/src/main/java/com/stradaos/launcher).

| Feature | Files | Rule in one line |
|---|---|---|
| Car data | `Mtc` | Reads the box's messages. See [the messages](can-box.md) |
| Which car | `Vehicle`, `Meter` | Hybrid only from OBD data (`0151` fuel type 17 to 22, or `015B` above 0) or the owner's choice. Maker from the OBD VIN, else from the CAN type. Unknown means gas and no emblem |
| Power flow | `Flow`, `FlowView`, `FlowPanel`, `Motion`, `Turn` | For hybrids with a mapped box. Guesses the state from the economy gauge, speed and motion sensor. Never shown as exact |
| Trip computer | `Trips`, `TripDb`, `TripsPanel` | One counter that only goes up; every view is a subtraction, so nothing is stored twice |
| Climate pop-up | `CabinView`, `ClimaFace`, `Wheel` | Appears for a few seconds when a value changes |
| Floating home | `Floating` | Map edge to edge; day and night follow the headlights; the player shows only with music |
| Sedan or SUV | `CarView.suv`, `FlowView.suv`, `assets/car/suv/` | Settings → Your vehicle → Car (`car_body`). Every drawing of the car changes: home, doors, welcome, trips. The SUV follows a 2016 to 2018 compact SUV. The data shown and the emblem rule do not change |
| 3D car | `CarView`, `assets/car/` | Appears when something opens, turns to that side, goes back when closed |
| The chosen car drives in | `CarArrival`, `CarFilm`, `assets/arrive/` | After the shape changes in Settings, on the way back to the home screen. Sedan: a parking lot at night. SUV: a rocky hill in the desert. It is a film, because a stereo needed 10 s to load the live scene and then managed 6 to 16 frames a second. The app gives the filmed car the chosen colour. The place fades into the real home screen, and the car stops where the home screen draws it. Only parked and with no route; a touch, Back or driving off ends it. If the film does not open, the home screen just stays. `car_arrival` turns it off, `snd_arrive` its sound |
| Arrival summary | `Arrival`, `ArrivalView` | Driver door opens, stopped, after 0.5 mi or more. Each drive once |
| Sounds | `Sounds`, `Cues`, `assets/sound/` | The same ones as the web demo. They lower the music for a moment, as navigation does; taps do not. Settings, Your vehicle, Sounds |
| Volume | `Volume`, `CabinView`, `VolumeFace`, `VolumeGuard`, `VolumeWindows`, `VolumeBox` | Sibling of the climate pop-up: same pop-up and cabin (`ClimaFace`, `Wheel`), with the air the car is blowing now (`Air`) and the sound over it. Sound is violet, gray when muted. [How](#volume) |
| Welcome | `CarWelcome` | When the screen wakes after a stop. A touch skips it |
| Settings | `Big`, `showBig` in `Main`, `assets/car/pics/` | Big buttons for 10 to 12 inch screens. [How](#settings) |
| Updates | `Updates.forkLatest`, `car/download/version.json` | Settings → About → **Check for updates** compares this app with the version on `main`. [How](#updates) |

## Settings

- First a grid of tiles, one for each page. A page has its sections on the left and its cards on the right, in two columns when they fit. On a
  vertical screen the sections go on top
- The smallest thing to press is 66 units high: 79 px on a 1920x720 screen. The whole card is the button, not only its switch
- Numbers have **−** and **+**. Hold to go on. A tap on the card opens the whole list
- The pages are the original's (`catMap`, `catVehicle`...). They call `section`, `row`, `toggle`, `segmented`; while `big` is on, those draw
  the big cards. So a new setting from the original shows up here by itself
- Sections with one or two rows are joined (`bigSplit`)
- Back goes from a page to the grid, then home. **Home** leaves at once
- The car pictures are stills of the 3D model: see [build.md](build.md#other-tools)

## Updates

- It asks GitHub for `car/download/version.json` on `main` (the API first, then the raw file). Only when the button is pressed, never by itself
- Newer: shows both versions and downloads `car/download/StradaOS-Car.apk`. Android checks that the signature is the same, and asks before
  installing
- Same or older: says you have the latest one. No internet: says so and gives the link

## Volume

| Stereo | What draws the factory popup | What StradaOS does |
|---|---|---|
| Microntek / HCT (Dasaita, Xtrons...) | The maker's own system service. The knob does not go through Android. It has no switch to turn the popup off | Listens to `com.microntek.VOLUME_CHANGED` and covers the popup whole with its own card. The first time it learns where the popup is, so it may be seen for a moment |
| Plain Android volume keys | Android | Handles the keys itself, so Android's popup never appears. In a call the keys stay with Android |

- Covering needs the accessibility service **StradaOS volume** (`VolumeGuard`): only its windows go above a system popup. It reads the size of new
  windows, which app they are from, and the volume keys. Nothing is saved except where the popup was
- Without the service: on Microntek the factory popup stays as it is, never both. On plain Android the card shows on the home screen only
- The air is the real one: color from each side's set temperature, strength and fan speed from the fan level, and the vents in use. Climate off, or no
  climate data: no air. Without A/C the air is never drawn blue, since it cannot come out colder than outside. The set temperature is used, not a measured one
- One pop-up with the climate (`CabinView`): the cabin and the air stay, and what is on them (`ClimaFace`, `VolumeFace`) fades to the last thing that moved.
  The cover is another window than the home screen's, so it takes over from where that one was. No layers are used for the fade, to stay light on the graphics chip
- It sits where the climate pop-up does, and moves only as far as needed to cover the factory popup
- Nothing shows over the reverse camera
- On Microntek it never changes the volume, it only shows it
- Nothing on the stereo is modified. Turning the service off brings the factory popup back

## Navigation

`FloatNav` (search bar, turns, arrival strip), `NavSearch` (search panel), `Address` (understands typed or spoken addresses),
`GoogleNav` (reads the guidance notification of Google Maps). Two guides:

- **StradaOS**: search, route and voice from the downloaded state map (Settings, Map & weather). Draws the route on the home map
- **Google Maps**: opens `google.navigation:`, comes back to the home screen, and shows each turn in the same design. Needs
  "Notification access". Google does not let other apps read its offline maps or its route line


## Speed limit, door warning, fuel check, smart destinations, replay, year in review

- Speed limit: `RoadInfo` asks OpenStreetMap when there is internet and keeps what it read. The mapsforge map has no limits, so offline
  use on new roads needs a limits file: `limits/limits.py` builds one per area, `LimitPack` reads it from `assets/limits/` or from the
  stereo's Downloads (`limits-*.bin`). Only roads with a limit on record are in it. Included: Pennsylvania with New Jersey, New York,
  Ontario. Ontario signs show the posted km/h, with mph below
- Several offline maps: `mapTick` in `Main` switches to the downloaded map that has roads where the car is
- `DoorWarn` (amber from 3 mph, red and repeated chime from 10), `FuelPlan` + `FuelView` (range sent by the car against the route, gas
  stations from the offline map), `Habits` (usual destination by place, weekday or weekend, and hour), `Track` + `ReplayView` (route of each
  drive, opened by hand), `YearStats` + `YearView`. `Demo` only feeds screenshots
- Routes and learned places live in the app's no-backup folder: they are not in Android's cloud backup nor in the settings export
- Music without a song name (some CarPlay apps) shows `Floating.Ribbon` instead of a source name


## Add another car

- **CAN box**: `Mtc` reads only the types in `known`. The same command means something else in another box, so a new type needs its own
  recording first. Settings has **Try with this box**, off by default, to read an unknown box like type 21 and see what matches
- **Emblem**: in `Wheel.java` copy the `Honda` class, draw the emblem in `badge`, use the name `Vehicle.brand` returns, and add it to `ALL`.
  For the 3D car add `paint-<name>.png` and `trim-<name>.png` in `assets/car/` and in `assets/car/suv/`. Without them it uses a plain ring
