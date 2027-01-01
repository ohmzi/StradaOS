# How each feature works

Source files are in [`app/src/main/java/com/stradaos/launcher/`](../../app/src/main/java/com/stradaos/launcher).

| Feature | Files | Rule in one line |
|---|---|---|
| Car data | `Mtc` | Reads the box's messages. See [the messages](can-box.md) |
| Power flow | `Flow`, `FlowView`, `FlowPanel`, `Motion`, `Turn` | For hybrids. Guesses the state from the economy gauge, speed and motion sensor. Never shown as exact |
| Trip computer | `Trips`, `TripDb`, `TripsPanel` | One counter that only goes up; every view is a subtraction, so nothing is stored twice |
| Climate pop-up | `ClimaView`, `Wheel` | Appears for a few seconds when a value changes |
| Floating home | `Floating` | Map edge to edge; day and night follow the headlights; the player shows only with music |
| 3D car | `CarView`, `assets/car/` | Appears when something opens, turns to that side, goes back when closed |
| Arrival summary | `Arrival`, `ArrivalView` | Driver door opens, stopped, after 0.5 mi or more. Each drive once |
| Welcome | `CarWelcome` | When the screen wakes after a stop. A touch skips it |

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


## Add a steering wheel for another brand

In `Wheel.java`, copy the `Plain` class, draw an emblem in `badge` (and change `spokes`, `rim` or `pad` if the wheel is
different), and add it to `ALL`. It shows up by itself in Settings, Your vehicle, Head unit, Steering wheel. The setting appears once there is more than one.
