# What the CAN box sends

Every CAN box type has its own messages. Only one is mapped so far: **type 21, Honda**, recorded in a 2020 hybrid sedan. Everything below is about that one.
To add another, record it with CAN Probe and write a section like this. The launcher and CAN Probe only listen.

Frames are `2E cmd len data checksum`. The unit's app repeats some as the broadcast `com.microntek.sync` (`cmd len data`).

- `33` trip: d1 live economy gauge (1 to 41, cut to 5 bits), d2-3 average mpg x0.1, d8-10 trip A x0.1, d11-12 range, d13 units
- `21` climate: d0 80 on, 40 A/C; d1 low nibble fan, 20 feet, 10 just changed; d2, d3 set temperature in °F.
  From the factory app, not seen yet: d0 08 auto; d1 80 windshield, 40 face. d0 20 is fresh air (recirculation off), seen on the car
- `24` doors: d0 40 driver, 10 rear left, 08 trunk seen; d1 01 reverse and 04 lights are likely
- `29` steering wheel, little endian x0.1 degrees, sent only in reverse. `24` and `29` and `D1` come only through the unit's CAN service
- `D1` d1 04 high beams (probable)
- `20` steering wheel buttons, `D0`, `D1`, `14`, `FF` not fully understood
- Not sent: speed, rpm, hybrid power flow, battery level, car ahead. `33` d6-7 looks like a battery level but climbs like an average


## When the car or the stereo turns on

- `32` (10 bytes), `33` with length `12`, `14` and `FF` change when the car or the stereo turns on. Meaning unknown. `32` may be the car's settings (guess)
- `D0` d0 was 40 on one day and 54 on another, steady for the whole drive, and FF for a moment at start. Unknown
- After the stereo went off and on, the unit's CAN service took a new listener and then sent it nothing, while the broadcasts went on. Seen once.
  CAN Probe 3.3 registers again after 15 s of silence. Whether that brings the messages back on a real unit is not known yet


## Volume (from the stereo, not the CAN box)

Microntek / HCT units send the broadcast `com.microntek.VOLUME_CHANGED` with four whole numbers. Recorded in the car, on a Dasaita with Android 13:

- `volume` the level now, `volumemax` 40, `curvolume` the same as `volume` in normal use
- `volume` 0 with `curvolume` 11, then `volume` 11 two seconds later: read as mute. **A guess**
- `type` was always 0. Meaning unknown

`com.microntek.backviewstart` and `backviewend` mark the reverse camera. From public code of another unit, **not seen on this one**.

## Battery level and car ahead

- Battery: OBD port, standard request `015B` (`A*100/255`), seen in public replies of 2020 Accord Hybrids
  ([OBDb](https://github.com/OBDb/Honda-Accord-Hybrid), CC BY-SA 4.0). Needs a Bluetooth OBD adapter. With it the drawn battery
  fills to the real level; without it no level is shown. Not compared with Honda's gauge yet
- Battery from the box itself: **not found.** Tried in the car with [CAN Probe](test-battery.md): the dash went from 5 to 8 bars in 8 minutes, over 1,572 messages.
  Nothing moved but `33` (economy gauge, both averages, trip, range) and two bits of `D1` that come and go by themselves. `D0` and `24` stayed the same
  `33` d6-7 rose by 10 for those 3 bars, and by 103 in an earlier drive, always with the average mpg: an average, not a battery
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
