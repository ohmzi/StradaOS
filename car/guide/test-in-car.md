# Testing version 16

For a car with Honda data, the only one mapped so far.

25 minutes parked, then a normal drive. Version 16 has **not been in a car yet**: this is the list to find out. If something is wrong, note the step and take a photo while parked.

> Park outside, never in a closed garage. Car ON, in Park, parking brake set.
> **Touch the screen only while parked.** On the drive, everything records by itself.

## 1. Install

- [ ] **On the stereo, download** StradaOS-Car.apk and CanProbe.apk from the [main page](https://github.com/ohmzi/StradaOS#download). A USB stick works too.
- [ ] **Open both and tap Install.** They install beside any other StradaOS and do not touch its data.
  - See: the map fills the screen, car and speed on top.
- [ ] **Settings, Your vehicle, Head unit: Car data is on.** Open a door to wake it up.
  - See: the car on the home screen stops saying "Waiting for data".
- [ ] **Answer "Is your car a hybrid?"** It asks once, parked, when GPS says you are still. Or set it in Settings, Your vehicle, Engine type.
  - See: a hybrid shows the battery inside the car; a gas car does not.

## 2. Parked: the home screen

- [ ] **Open and close each door and the trunk.**
  - See: the 3D car opens the same one.
  - Hear: it opens and closes, from its side.
- [ ] **With the radio on, then with Bluetooth music, tap around the map.**
  - Hear: soft taps. The music never stops. If it does, turn off Settings, Your vehicle, Tap sound, and write down which source it was.
- [ ] **Headlights on, then off.**
  - See: dark screen, then light.
- [ ] **Change the temperature.**
  - See: the dash pops up with moving air, then leaves.
- [ ] **Answer "Replace the volume popup?"** with Open Accessibility, then turn on "StradaOS volume". It asks once. Later it is in Settings, Your vehicle, StradaOS volume.
  - If Android says "Restricted setting": Settings, Your vehicle, App info, three dots, Allow restricted settings. Then try again.
- [ ] **Turn the volume knob, then use the wheel buttons. Then mute.** Do it on the home screen and with another app open.
  - See: the StradaOS volume only, the same dash as the climate pop-up, with violet sound waves. The first time, the factory one may flash while StradaOS learns where it is.
  - Write down: any edge of the factory popup still showing, and if mute says "Muted". A photo helps.
- [ ] **Move the volume with the heat on, then with A/C, then with climate off.** Try fan 1 and fan 7.
  - See: orange air, blue air, no air. The small fan turns slow, fast, or stands still.
- [ ] **Turn the volume to the top and keep turning.** StradaOS shows itself only when the level changes.
  - Write down: if the factory popup shows there.
- [ ] **Turn the car off and on, then move the volume.**
  - See: still the StradaOS one. Some stereos switch accessibility off when they stop an app.
- [ ] **In reverse, foot on the brake, have a passenger move the volume.**
  - See: nothing of StradaOS over the camera.
- [ ] **Play a song, then stop it.**
  - See: the player appears, then leaves.
- [ ] **Tap "Where to?", pick a place, Start, then End.** Try it with Google Maps too.
  - See: a route and the first turn, then the normal screen. On the drive, hear a soft chime before each turn and two notes at the turn.

## 3. Parked: CAN Probe

10 minutes. A helper at the doors makes it easier.

- [ ] **Open CAN Probe.**
  - See: "CAN box: connected".
- [ ] **Tap START on each step and do what the big text says:** quiet, left signal, right signal, hazards, driver seat heat, passenger seat heat, low beams, high beams, front defrost, the four doors, trunk, hood.
  - See: "FOUND" beside the step.
  - "Nothing changed" is a useful answer too. No need to repeat it.
  - "No data" is not an answer: wait until it says "connected", and tap START again. Still no data after a minute? Restart the stereo.
- [ ] **Keep the file, whatever it says.** It is in the stereo's Downloads: `canprobe-` and the date. Take the newest.

> **Hood:** the engine can start by itself. Lift it, close it, and keep hands, hair and sleeves out.

## 4. The drive

- [ ] **Still parked: Settings, Your vehicle, Head unit, turn on Record a drive.**
- [ ] **Drive 10 to 30 minutes.** Leave the screen alone.
- [ ] **Park, then open your door.**
  - See: "You arrived", with miles, time and battery share.
- [ ] **Tap Watch drive.**
  - See: your route drawing itself in colors.
- [ ] **Turn Record a drive off and keep the file.** It is in Downloads: `StradaOS-drive-` and the date. It holds speed and fuel use, never the place.
- [ ] **Next time you start the car.**
  - See: the welcome, about 6 seconds, once.

Had a passenger? Ask if the speed limit signs were right. A video **by the passenger** of the stereo and the car's own power flow together helps most.

## Go back

In the stereo's own settings: Apps, Default apps, Home app, pick the one you had. Then uninstall StradaOS Car if you want: that erases its trips.
