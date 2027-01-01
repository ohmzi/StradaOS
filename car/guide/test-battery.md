# Hybrid battery test, with CAN Probe

> **Not tested in a car yet.** Tested with a made up adapter and made up messages only.

It answers two questions: how full is the hybrid battery, and does the CAN box say it too? The box messages recorded so far do not show it. If one
does, the launcher can show the level without an adapter.

| | With a Bluetooth OBD adapter | Without one |
|---|---|---|
| Level | Live percentage on the screen | No number |
| Search in the box messages | By itself, while you drive | You count the bars on the dash, parked |

The level is the standard OBD read `015B`. Honda's own gauge may use another scale, so it can differ from the dash. Marking the bars shows by how much.
CAN Probe still only listens to the CAN box. It asks the OBD adapter for two things: which reads the car has, and the level. It never clears codes or changes anything.

## Parked, 3 minutes

Car ON (READY), in Park, parking brake set.

- [ ] **With an adapter: pair it in the unit's Bluetooth settings.** The code is usually 1234 or 0000. It has to be a classic Bluetooth ELM327, not Wi-Fi or Bluetooth LE.
  - If StradaOS or another app uses the adapter, turn that off first. An adapter talks to one app at a time.
- [ ] **Open CAN Probe and tap "Hybrid battery (not tested yet)".**
  - See: "CAN box: connected".
- [ ] **Tap "Choose OBD adapter" and pick it.**
  - See: a percentage in less than a minute. "The car does not give a battery level" is an answer too.
- [ ] **Tap START.** The home screen can go back in front: it keeps recording.
- [ ] **Set the number of bars the dash shows, and tap it.**

## The drive, 20 minutes or more

- [ ] **Driver: nothing to touch.** The buttons are hidden while GPS says the car moves. Hills and town driving move the level most.
- [ ] **Without an adapter:** at each stop where you are parked, mark the bars again. It needs 8 marks or more, going up and down.

## Parked again

- [ ] **Tap "Stop and save".** It also saves by itself every 2 minutes and 20 seconds after you stop.
- [ ] **Keep the file, whatever it says.** It is in Downloads: `canprobe-battery-` and the date. It holds the box's messages, the level and the speed, never the place.

## How it decides

- It compares each byte, each half of a byte and each pair of bytes with the level
- The level must go up and down first: 15 points and two changes of direction with an adapter, 3 bars and two changes without. A level that only climbs looks like any counter
- "GUESS" means the byte moved with the level on this drive. It needs a second drive that agrees before the launcher uses it
