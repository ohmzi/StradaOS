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
- `D1` d1 04 high beams (probable)
- `20` steering wheel buttons, `D0`, `D1`, `14`, `FF` not fully understood
- `33` d4-5: no value on 2026-12-30, 26.8 all through the 2027-01-01 drive. **A guess**: average of an earlier drive
- Not seen in any recording: coolant temperature, oil temperature, outside temperature, speed, rpm, hybrid power flow, battery level, car ahead.
  Two drives were searched: the only bytes that move gradually are in `33`, and they are the averages, trip and range. The unit's own
  `com.canbus.temperature`, `canbus.rpm` and `canbus.speed` broadcasts never came either. Not checked: whether the box sends more while the stereo's own car pages are open
- Why `33` d6-7 is the trip A average: trip A miles divided by it gives fuel that keeps growing across both drives (0.45 gallons at 1.4 miles,
  0.68 at 9.8, 1.14 at 19.5), which a battery level or a temperature would not do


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
- Battery from the box itself: CAN Probe can [look for it](test-battery.md), against the bars on the dash. Not tried in the car yet.
  In a 40 minute recording `33` d6-7 went from 3.1 to 13.4 (x0.1), in step with the average mpg and every 10 s like it. Guess: an average, not a battery
- Car ahead: Honda uses CAN messages `30C` (icon) and `39F` (distance) on F-CAN B. Not known whether the OBD port repeats them.
  To be checked with an adapter in listen-only mode before drawing anything


## Still to check

- Power flow is an estimate. On the car, v6 showed the same as Honda 54% of the time (measured on a video). In simulation the current
  rules give 55 to 67%, and 58 to 76% once the motion sensor is in use. `Record a drive` plus a video of the dash is the way to tune it
- Front defroster alone: how the box reports it was never recorded
- The motion sensor part was only tested with a simulated sensor
- Gallons are worked out from the car's average. Compare with the pump
- How often the car restarts its average (mpg is blank until then)

`accord-hybrid-obd-readings.csv` is based on [OBDb](https://github.com/OBDb/Honda-Accord-Hybrid) (CC BY-SA 4.0).
