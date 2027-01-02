# What the CAN box sends

Every CAN box type has its own messages. Only one is mapped so far: **type 21, Honda**, recorded in a 2020 hybrid sedan. Everything below is about that one.
To add another, record it with CAN Probe and write a section like this. The launcher and CAN Probe only listen.

Frames are `2E cmd len data checksum`. The unit's app repeats some as the broadcast `com.microntek.sync` (`cmd len data`).

- `33` trip: d1 live economy gauge (1 to 41, cut to 5 bits), d2-3 average mpg x0.1, d6-7 trip A average mpg x0.1 (worked out from recordings, not compared with the dash),
  d8-10 trip A miles x0.1, d11-12 range, d13 units
- `21` climate: d0 80 on, 40 A/C; d1 low nibble fan, 20 feet, 10 just changed; d2, d3 set temperature in °F.
  From the factory app, not seen yet: d0 08 auto; d1 80 windshield, 40 face. d0 20 is fresh air (recirculation off), seen on the car
- `24` doors: d0 40 driver, 10 rear left, 08 trunk seen; d1 01 reverse and 04 lights are likely
- `29` steering wheel, little endian x0.1 degrees, sent only in reverse. `24` and `29` and `D1` come only through the unit's CAN service
- `D1` d1 `04` left signal, `80` right signal. Seen on the car on 2027-01-01, parked, left first and then right: 04 for about 7 s, 80 for about 8.5 s. Steady while on,
  not blinking, repeated about every 2 s, `00` otherwise. This box does not send the hazards: on in two runs, `D1` stayed `00 00` in all 37
  frames of the second one and `24` stayed `01 02` in all 15, no new frame. StradaOS would take both bits together for hazards, a **guess**
  Before this, 04 was taken for the high beams. That was wrong: the high beams are unknown, and StradaOS no longer draws them
- `24` d1 went from 02 to 03 when the car went into reverse, which supports 01 = reverse
- `20` steering wheel buttons, `D0`, `D1`, `14`, `FF` not fully understood
- `33` d4-5: no value on 2026-12-30, 26.8 all through the 2027-01-01 drive. **A guess**: average of an earlier drive
- Not seen in any recording: coolant temperature, oil temperature, outside temperature, speed, rpm, hybrid power flow, battery level, car ahead.
  Two drives were searched: the only bytes that move gradually are in `33`, and they are the averages, trip and range. The unit's own
  `com.canbus.temperature`, `canbus.rpm` and `canbus.speed` broadcasts never came either. Not checked: whether the box sends more while the stereo's own car pages are open
- Why `33` d6-7 is the trip A average: trip A miles divided by it gives fuel that keeps growing across both drives (0.45 gallons at 1.4 miles,
  0.68 at 9.8, 1.14 at 19.5), which a battery level or a temperature would not do


## When the car or the stereo turns on

- `32` (10 bytes), `33` with length `12`, `14` and `FF` change when the car or the stereo turns on. Meaning unknown. `32` may be the car's settings (guess)
- `D0` d0 was 40 on one day and 54 on another, steady for the whole drive, and FF for a moment at start. It went from `54 00` to `40 00` when the car went into reverse. Unknown
- After the stereo went off and on, the unit's CAN service took a new listener and then sent it nothing, while the broadcasts went on. Seen once.
  CAN Probe 3.3 registers again after 15 s of silence. Whether that brings the messages back on a real unit is not known yet

## When doors, lights and reverse stop

Seen on the stereo on 2027-01-01, right after installing a new StradaOS over the running one: the unit's CAN app went on reading the box (28 raw frames in
40 s) and called no listener, while its broadcasts went on. Only the frames that come through its service are lost: `24`, `29`, `D1`.

- Likely cause, read from that app's code, not seen live: it walks its listeners with `RemoteCallbackList`. If one dies during its call, the walk never ends,
  and every later one fails. Then only a restart of the stereo helps
- So StradaOS answers each call at once, unregisters before it opens the installer for an update, and never stops or restarts the CAN app
- It also happened without an install, on 2027-01-02: the stereo went into a short standby and force-stopped every app, StradaOS too, 1.9 s after the first
  sign ("Power off" window). After that, no door data until a restart. Seen once
- Microntek's service sends the broadcast `com.microntek.bootcheck` with the text `class` = `poweroff` at power off. Read from public code of other units
  (PX5, PX6), not yet seen on this one. StradaOS unregisters on it, on screen off and on shutdown, and registers again 10 s later with the screen on.
  As a backup it also lets go for 4 s each time its home screen goes to the back: here that came 0.9 s before the force-stop. Checked in the emulator with a stand-in
  CAN app, not on the car
- To see it: `adb logcat -v time -s StradaMtc`
- `Mtc.Car.deaf`: three broadcasts and 20 s without one frame from the service. The home screen says **No door data** and the doors are not taken as closed
- It also registers again after a silence, slower each time. That helps if the service only forgot its listeners. It does not repair the jam

## Volume (from the stereo, not the CAN box)

Microntek / HCT units send the broadcast `com.microntek.VOLUME_CHANGED` with four whole numbers. Recorded in the car, on a Dasaita with Android 13:

- `volume` the level now, `volumemax` 40, `curvolume` the same as `volume` in normal use
- `volume` 0 with `curvolume` 11, then `volume` 11 two seconds later: read as mute. **A guess**
- `type` was always 0. Meaning unknown

`com.microntek.backviewstart` and `backviewend` mark the reverse camera. From public code of another unit, **not seen on this one**.

## Battery level and car ahead

- Coolant and oil temperature: OBD port, standard requests `0105` and `015C` (`A-40` °C). With a Bluetooth OBD adapter the power flow screen shows
  the ones the car answers, and hides them a minute after the last reading or when the adapter disconnects. Checked in an emulator against a
  simulated adapter, not in a car. Whether the 2020 Accord Hybrid answers `015C` is not known
- Battery: OBD port, standard request `015B` (`A*100/255`), seen in public replies of 2020 Accord Hybrids
  ([OBDb](https://github.com/OBDb/Honda-Accord-Hybrid), CC BY-SA 4.0). Needs a Bluetooth OBD adapter. With it the drawn battery
  fills to the real level; without it no level is shown. Not compared with Honda's gauge yet
- Battery from the box itself: **not found.** Tried in the car with [CAN Probe](test-battery.md): the dash went from 5 to 8 bars in 8 minutes, over 1,572 messages.
  Nothing moved but `33` (economy gauge, both averages, trip, range) and two bits of `D1` that come and go by themselves. `D0` and `24` stayed the same
  `33` d6-7 rose by 10 for those 3 bars, and by 103 in an earlier drive, always with the average mpg: the trip A average, see above, not a battery
- Car ahead: Honda uses CAN messages `30C` (icon) and `39F` (distance) on F-CAN B. Not known whether the OBD port repeats them.
  To be checked with an adapter in listen-only mode before drawing anything


## Heated seats

**Levels are not sent by this box. Seen on the car**, 2027-01-01, parked, in the 2020 hybrid sedan. What the unit's CAN app reads was watched live,
read only, for about 6.5 minutes, while both seats were stepped through 3, 2, 1 and off. The driver door and a fan step showed up at once, so the
data was live. Nothing followed the seats. Other seat functions were not tested.

- Only `21`, `24`, `33`, `D0` and `D1` arrived. `24` was `01 02` with the doors closed and `41 02` with the driver door open. `D1` stayed `00 00`.
  `33` came every 30 s, `21` in bursts when the climate changed
- `D0` was always `54 00` and matched neither the seats nor the doors. Meaning unknown
- The unit's own CAN app agrees: its climate code for type 21 always turns its seat display off
- None of them was identified as battery level, coolant or oil temperature. Short and parked, so this proves nothing about driving

The home screen draws a seat icon only for a level above 0. Nothing sets a level, so the icons stay hidden with this box. Another box type may send it.


## Still to check

- Power flow is an estimate. On the car, v6 showed the same as Honda 54% of the time (measured on a video). In simulation the current
  rules give 55 to 67%, and 58 to 76% once the motion sensor is in use. `Record a drive` plus a video of the dash is the way to tune it
- Front defroster alone: how the box reports it was never recorded
- The motion sensor part was only tested with a simulated sensor
- Gallons are worked out from the car's average. Compare with the pump
- How often the car restarts its average (mpg is blank until then)

`accord-hybrid-obd-readings.csv` is based on [OBDb](https://github.com/OBDb/Honda-Accord-Hybrid) (CC BY-SA 4.0).
