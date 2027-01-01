# Hybrid battery test, with CAN Probe

> **Not tested in the car yet.** Tested in an emulator with made up messages only.

It answers one question: does the CAN box wired to the stereo say how full the hybrid battery is? It only listens. No adapter is needed.

**It may well be no.** In a 40 minute recording, part of it a drive, every byte that moved is explained by something else, or does not behave like a battery. What was never tried:
opening the stereo's own car pages, which may make the box send more, and comparing with the bars on the dash.

## Parked, about 20 minutes

Park **outdoors**: the engine starts by itself to charge. Car ON (READY), in Park, parking brake set, A/C on. Show the battery bars on the dash.

- [ ] **Open CAN Probe and tap "Hybrid battery (not tested yet)".**
  - See: "CAN box: connected". If not, stop here.
- [ ] **Tap START.** Count the battery bars on the dash, set the number with − and +, and tap the blue button.
- [ ] **Open each of the stereo's own car pages for 30 seconds:** vehicle info, and hybrid or energy if it has one. Then come back to CAN Probe.
  - See: anything new appears under "New from the box".
- [ ] **Each time the bars change, set the number and tap again.** 8 marks or more, going down and up. The A/C should drain the battery, and the engine fill it again.
  - See: "GUESS" in green if a message follows the bars.
- [ ] **Tap "Stop and save".** Send the file, whatever it says. It is in Downloads: `canprobe-battery-` and the date. It holds the box's messages and the GPS speed, never the place.

Too few changes while parked? Leave it recording, drive, and mark the bars again each time you are parked. **Never while driving:** the buttons hide while GPS says the car moves.
It saves by itself every 2 minutes, and 20 seconds after you stop.

## How it decides

- It compares each byte, each half of a byte and each pair of bytes with the bars you marked
- The bars must move by 3 or more and change direction twice. A level that only climbs looks like any counter
- "GUESS" means the byte moved with the bars this time. It needs a second test that agrees before the launcher uses it
- "New from the box" lists messages and bits that never moved in the drives recorded before
