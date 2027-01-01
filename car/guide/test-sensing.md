# Driver assistance test, for Honda

> **Not tested in the car yet.** Wait until the front camera is repaired and the dash shows no Honda Sensing warning. Before that, the result means nothing.

It answers one question: does the CAN box say anything about cruise, lane keeping, or the car ahead? It only listens. If the answer is yes, the
launcher can draw the car ahead. If not, it would need an adapter, which is a separate decision.

## Parked, 3 minutes

Park outside, car ON, in Park, parking brake set.

- [ ] **Open CAN Probe and tap "Honda Sensing (not tested yet)".**
  - See: "CAN box: connected". If not, stop here.
- [ ] **Tap START on each step and do what the big text says:** quiet, cruise main, following distance, lane keeping.
  - See: "FOUND" or "nothing changed". Both are useful.
- [ ] **Tap START THE DRIVE.** The home screen can go back in front: it keeps recording.

## The drive, 15 minutes or more

- [ ] **Driver: nothing to touch.** Drive as usual. Use cruise and lane keeping only where you normally would.
- [ ] **Passenger, only if there is one:** hold the bottom button for a second, then tap "Car ahead", "Cruise set" or "Lane lines" when the dash shows it, and again when it
  goes away. Twice or more of each helps most.

## Parked again

- [ ] **Hold the bottom button, then tap "Parked: stop and save".** It also saves by itself every 2 minutes and 20 seconds after you stop, so forgetting is fine.
- [ ] **Keep the file, whatever it says.** It is in Downloads: `canprobe-sensing-` and the date. It holds the box's messages and the speed, never the place.

## How it decides

- `Sensing.known` lists what already moved in the drives recorded without Honda Sensing. Anything else shows under "Worth a look"
- With a passenger's marks, it also looks for the bits that follow them
