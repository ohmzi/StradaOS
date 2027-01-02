<div align="center">

<h1>StradaOS, awake to your car</h1>

<p><b>A new layout for StradaOS that shows what your car is doing, live.</b></p>

<a href="https://stradaos.ohmz.cloud#drive"><img src="/car/showcase/previews/hero.webp" width="100%" alt="One drive on the home screen: the welcome, the door, a destination, climate, driving, a door left open, the trunk, the drive summary and the mpg details"></a>

<a href="https://github.com/ohmzi/StradaOS/raw/main/car/download/StradaOS-Car.apk"><img src="/car/showcase/buttons/download.svg" height="44" alt="Download the app"></a>&nbsp;
<a href="https://stradaos.ohmz.cloud"><img src="/car/showcase/buttons/demo.svg" height="44" alt="Try the live demo"></a>&nbsp;
<a href="#the-original-stradaos"><img src="/car/showcase/buttons/original.svg" height="44" alt="The original StradaOS"></a>

<a href="#download"><img src="https://img.shields.io/badge/version-28-FE3211?labelColor=16181d" alt="Version 28"></a>
<a href="#will-it-work-in-my-car"><img src="https://img.shields.io/badge/car_data-Honda_so_far-FE3211?labelColor=16181d" alt="Car data: Honda so far"></a>
<a href="/LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-FE3211?labelColor=16181d" alt="License: GPL-3.0"></a>

</div>

## What it is

A home screen for Android car stereos that listens to the car. It reads the small CAN box already behind the stereo, adds GPS and motion,
and draws your car live: what moves it, which door is open, how far it can go.

It is made for any car. What your CAN box sends, and the app understands, comes alive on the screen. **So far only Honda messages are mapped** (CAN type 21, from a hybrid
sedan). In other cars you get the new map layout, your speed and your trips; doors, climate, lights and range wait until someone records theirs: [help add your car](#add-your-car).

- **It only listens.** It never sends a command to the car.
- **No account, no ads, no tracking.** Your trips and routes stay on the stereo.
- **Free and open source.** Made on top of [StradaOS](https://github.com/lordnordic-debug/StradaOS).

## One drive, start to finish

This is how it goes on a normal evening: 32 minutes from work to home. **[Play the whole drive](https://stradaos.ohmz.cloud#drive)** in the demo, or jump to any moment of it. **Try it** opens that one feature, where the screen answers to touch.

<table>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#welcome"><img src="/car/showcase/previews/drive-welcome.webp" width="100%" alt="1. It says hello"></a>
<h3>1. It says hello</h3>
<p>Start the car. It lights up, greets you, and settles onto the home screen.</p>
<a href="https://stradaos.ohmz.cloud#welcome"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 1. It says hello"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#doors"><img src="/car/showcase/previews/drive-in.webp" width="100%" alt="2. You get in"></a>
<h3>2. You get in</h3>
<p>Open your door, and a 3D car turns to that side and opens it too.</p>
<a href="https://stradaos.ohmz.cloud#doors"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 2. You get in"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#search"><img src="/car/showcase/previews/drive-place.webp" width="100%" alt="3. You pick a place"></a>
<h3>3. You pick a place</h3>
<p>Type or say it, and tap Start. It checks that you have enough range. Offline with a downloaded map, or guided by Google Maps.</p>
<a href="https://stradaos.ohmz.cloud#search"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 3. You pick a place"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#climate"><img src="/car/showcase/previews/drive-climate.webp" width="100%" alt="4. You warm up"></a>
<h3>4. You warm up</h3>
<p>Change the temperature, and the dash appears with the air moving.</p>
<a href="https://stradaos.ohmz.cloud#climate"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 4. You warm up"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#power"><img src="/car/showcase/previews/drive-go.webp" width="100%" alt="5. You drive"></a>
<h3>5. You drive</h3>
<p>Next turn, speed limit, music, and what moves the car. This sample is a hybrid: battery, engine or both, as an estimate. A gas car shows its engine only.</p>
<a href="https://stradaos.ohmz.cloud#power"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 5. You drive"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#doors"><img src="/car/showcase/previews/drive-stop.webp" width="100%" alt="6. You stop, and somebody gets in"></a>
<h3>6. You stop, and somebody gets in</h3>
<p>The speed falls to zero, and the rear door opens on the screen.</p>
<a href="https://stradaos.ohmz.cloud#doors"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 6. You stop, and somebody gets in"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#doorwarn"><img src="/car/showcase/previews/drive-alert.webp" width="100%" alt="7. You leave with that door open"></a>
<h3>7. You leave with that door open</h3>
<p>It tells you which one. Past 10 mph it turns red and chimes. Stop, close it, and it says all closed.</p>
<a href="https://stradaos.ohmz.cloud#doorwarn"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 7. You leave with that door open"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#doors"><img src="/car/showcase/previews/drive-trunk.webp" width="100%" alt="8. You are home"></a>
<h3>8. You are home</h3>
<p>Park and open the trunk. The car turns around to show it.</p>
<a href="https://stradaos.ohmz.cloud#doors"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 8. You are home"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#arrival"><img src="/car/showcase/previews/drive-summary.webp" width="100%" alt="9. It sums up the drive"></a>
<h3>9. It sums up the drive</h3>
<p>Open your door: distance, mpg, time, and for a hybrid how much ran on battery.</p>
<a href="https://stradaos.ohmz.cloud#arrival"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 9. It sums up the drive"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#trips"><img src="/car/showcase/previews/drive-mpg.webp" width="100%" alt="10. You look at the mpg"></a>
<h3>10. You look at the mpg</h3>
<p>This drive, since refuel, trips A and B, the month, everything. Any past drive can be played back.</p>
<a href="https://stradaos.ohmz.cloud#trips"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: 10. You look at the mpg"></a>
</td>
</tr>
</table>

Every picture is the real design, playing in the demo. The drive and its numbers are made up, and the whole of it has not been run in a car yet: see [what is tested](#what-is-tested).

<details>
<summary><b>Thirteen more</b>: speed limits, drive replay, fuel check, smart destinations, year in review, volume and others</summary>

<br>

<table>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#limit"><img src="/car/showcase/previews/limit.webp" width="100%" alt="It knows the limit"></a>
<h3>It knows the limit</h3>
<p>The sign sits beside your speed. Go over it, and both turn red. Works offline in Pennsylvania, New Jersey, New York and Ontario.</p>
<a href="https://stradaos.ohmz.cloud#limit"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: It knows the limit"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#replay"><img src="/car/showcase/previews/replay.webp" width="100%" alt="It plays it back"></a>
<h3>It plays it back</h3>
<p>Your route draws itself, colored by what moved the car. Drag the speed line to jump.</p>
<a href="https://stradaos.ohmz.cloud#replay"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: It plays it back"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#fuel"><img src="/car/showcase/previews/fuel.webp" width="100%" alt="Can I make it?"></a>
<h3>Can I make it?</h3>
<p>Checks a route against your range, and offers a gas station if it is tight.</p>
<a href="https://stradaos.ohmz.cloud#fuel"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Can I make it?"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#smart"><img src="/car/showcase/previews/smart.webp" width="100%" alt="Smart destinations"></a>
<h3>Smart destinations</h3>
<p>Learns where you go and when. On a weekday morning, Work is already there.</p>
<a href="https://stradaos.ohmz.cloud#smart"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Smart destinations"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#power"><img src="/car/showcase/previews/power.webp" width="100%" alt="It shows what moves the car"></a>
<h3>It shows what moves the car</h3>
<p>Battery, engine or both, drawn live inside the car. Brake, and the energy runs back. That is for hybrids, and it is an estimate: the car does not share the real one. A gas car shows its engine only.</p>
<a href="https://stradaos.ohmz.cloud#power"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: It shows what moves the car"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#doors"><img src="/car/showcase/previews/doors.webp" width="100%" alt="It opens when you do"></a>
<h3>It opens when you do</h3>
<p>Open a door, the trunk or the hood, and a 3D car turns to that side and opens it too.</p>
<a href="https://stradaos.ohmz.cloud#doors"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: It opens when you do"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#year"><img src="/car/showcase/previews/year.webp" width="100%" alt="Year in review"></a>
<h3>Year in review</h3>
<p>Five short pages, with your car turning beside them.</p>
<a href="https://stradaos.ohmz.cloud#year"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Year in review"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#music"><img src="/car/showcase/previews/music.webp" width="100%" alt="Music"></a>
<h3>Music</h3>
<p>Shows only while something plays.</p>
<a href="https://stradaos.ohmz.cloud#music"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Music"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#battery"><img src="/car/showcase/previews/battery.webp" width="100%" alt="Real battery level"></a>
<h3>Real battery level</h3>
<p>With a Bluetooth OBD adapter. Without one, no number is shown.</p>
<a href="https://stradaos.ohmz.cloud#battery"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Real battery level"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#yours"><img src="/car/showcase/previews/yours.webp" width="100%" alt="Make it yours"></a>
<h3>Make it yours</h3>
<p>Pick your car’s color. Keep or hide the app bar.</p>
<a href="https://stradaos.ohmz.cloud#yours"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Make it yours"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#lights"><img src="/car/showcase/previews/lights.webp" width="100%" alt="Lights and signals"></a>
<h3>Lights and signals</h3>
<p>The screen goes dark with your headlights. Turn signals are drawn, not connected yet.</p>
<a href="https://stradaos.ohmz.cloud#lights"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Lights and signals"></a>
</td>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#seats"><img src="/car/showcase/previews/seats.webp" width="100%" alt="Heated seats"></a>
<h3>Heated seats</h3>
<p>One to three waves for the level. Drawn only: the one CAN box mapped so far does not send it.</p>
<a href="https://stradaos.ohmz.cloud#seats"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Heated seats"></a>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<a href="https://stradaos.ohmz.cloud#volume"><img src="/car/showcase/previews/volume.webp" width="100%" alt="Volume"></a>
<h3>Volume</h3>
<p>Turn the knob, and the dash appears with violet sound waves over the air that is blowing now: warm, cool, or none. In the demo, the music follows it.</p>
<a href="https://stradaos.ohmz.cloud#volume"><img src="/car/showcase/buttons/try.svg" height="34" alt="Try it: Volume"></a>
</td>
</tr>
</table>

</details>

## Download

| File | What it is |
|---|---|
| [**StradaOS-Car.apk**](https://github.com/ohmzi/StradaOS/raw/main/car/download/StradaOS-Car.apk) | The home screen |
| [CanProbe.apk](https://github.com/ohmzi/StradaOS/raw/main/car/download/CanProbe.apk) | Optional. Records what your CAN box sends, to help add other cars, and [looks for the hybrid battery level](/car/guide/test-battery.md). Version 3.3 |

Version 28: climate and volume share one pop-up, with the air that is really blowing. The car shows its turn signals, and its 3D drawing is lighter. Map and search recover by themselves after an internet cut. Coolant and oil temperature show with an OBD adapter. A new version installs over the old one, and your data stays. Had **StradaOS Accord** (version 13)? This is a separate app: uninstall the old one, its trips do not carry over.

### Will it work in my car?

| You need | Tried with |
|---|---|
| For live car data, an Android stereo of the Microntek / HCT family | Dasaita, Android 13, 1920 x 720 |
| And its CAN box set to type 21 (Honda) | One 2020 hybrid sedan |

Other cars and stereos have not been tried. What you see depends on what the car says:

| On the screen | When |
|---|---|
| New map layout, speed | Any screen at least 2.2 times as wide as it is tall. Other screens keep the original layouts. Speed comes from GPS or an OBD adapter |
| Trips | Any car. Distance from speed when the box does not send it; fuel use with an OBD adapter |
| Doors, climate, lights, range | A CAN box type that is mapped. Today: type 21, Honda |
| Hybrid power flow | An OBD adapter reports hybrid data, or you say it is a hybrid: it asks once, parked, when the box is mapped. The split between battery and engine also needs the economy gauge of a mapped box. Otherwise, gas only |
| Honda emblem | The CAN box is type 21, or the OBD adapter reads a Honda VIN. Otherwise, a plain ring |
| The car's shape | Sedan, or SUV if you choose it in Settings |

### Add your car

1. Parked, install **CanProbe.apk** and follow its steps: doors, lights, signals, seats. It only listens to the CAN box.
2. It saves a text file in Downloads, with the box's messages, the stereo's model and the GPS speed, never the place. Read it before you share it.
3. Compare it with [the messages known so far](/car/guide/can-box.md), and propose the new ones in a [pull request](https://github.com/ohmzi/StradaOS/pulls).

### Install

Do this parked.

1. On the stereo, open this page in the browser and download **StradaOS-Car.apk**. A USB stick works too.
2. Open the file and tap **Install**. Allow it if Android asks.
3. Follow the first questions, allow location, and choose it as the home app.
4. Open a car door. The car on the screen should wake up. If it does not, look in **Settings, Your vehicle, Head unit**: the brand should be Microntek, and **Car data** on.
5. In **Settings, Map & weather**, download the map of each state you drive in.
6. For Google Maps turns and song names on the home screen, allow **Notification access**.
7. For the StradaOS volume over every app, and over the stereo's own popup, turn on **StradaOS volume** in Android's Accessibility settings. StradaOS asks once. Turn it off there and the factory popup is back.

It installs beside the official StradaOS and does not replace it. To go back, choose your old home app in Android's settings, then uninstall.

## How it works

```mermaid
flowchart LR
  A[Your car] --> B[CAN box]
  B -->|doors, lights, climate, trip, range| C[StradaOS]
  G[GPS and motion sensor] --> C
  M[Offline maps and speed limits] --> C
  O[OBD adapter, optional] -.->|battery level| C
  C --> D[Home screen]
```

| Guide | What is inside |
|---|---|
| [How each feature works](/car/guide/features.md) | The rules behind every feature, and its source file |
| [What the CAN box sends](/car/guide/can-box.md) | Every message understood so far, byte by byte |
| [Test the app in the car](/car/guide/test-in-car.md) | The checklist, step by step. Not done yet |
| [Driver assistance test](/car/guide/test-sensing.md) | Does a Honda CAN box know about cruise, lanes, or the car ahead? Not tried in the car yet |
| [Build and test](/car/guide/build.md) | Where development happens: build the app, run the tests, play a drive in an emulator |
| [The live demo](/car/showcase/README.md) | Host it, or put one feature on your own page |

## What is tested

This is a young project. Honest status:

| Part | Tested |
|---|---|
| Power flow, climate pop-up, doors, trip data | In one Honda hybrid, in early versions. The power flow agreed with the car's own display 54% of the time |
| The new home screen, 3D car, navigation, speed limits, warnings, replay, year in review | In a simulator with recorded drives. **Not in the car yet** |
| Any-car layout, gas-only view, hybrid question, Honda emblem | In an emulator and in code tests. **Not in any car yet** |
| Sounds | In an emulator with a made-up drive. **Not in any car yet**, so nobody has heard them through car speakers |
| Volume display | In an emulator, over a stand-in for the stereo's popup. **Not in any car yet** |
| Google Maps guidance, battery level | With stand-ins, not the real app or adapter |
| Turn signals | Drawn only. Their message has not been found yet |
| Heated seats | Drawn only. Checked in the car: the one CAN box mapped so far does not send them, so the icons stay hidden |
| Car ahead, cruise speed, lane lines | Not built. CAN Probe can look for their messages, not tried in the car yet |

## Safety and privacy

- Set it up while parked. While driving, the road comes first. The car's own dash is always right.
- Routes and learned places are left out of Android's cloud backup. Routes delete themselves after 90 days.
- With internet, map, search, route, weather and speed limit lookups send the place involved to public map services. The [original privacy page](/PRIVACY.md) lists them.

## The original StradaOS

This is a **fork, not the official app**. StradaOS is made by [lordnordic-debug](https://github.com/lordnordic-debug/StradaOS) and does far more than this layout: many
themes, navigation, engine data by OBD-II, StradaOS Link, and 14 languages. All of that is here because of that work.

| Where | Link |
|---|---|
| **Original README**, kept here untouched | [English](/README.en.md) · [Español, Português, Türkçe](/README.md) |
| **Original project** | [GitHub](https://github.com/lordnordic-debug/StradaOS) · [stradaos.org](https://stradaos.org/en/) · [Google Play](https://play.google.com/store/apps/details?id=com.stradaos.launcher) |
| **What this fork adds** | The [`car/`](/car) folder, and changes inside [`app/`](/app). Everything else is the original |

Like StradaOS? Star and support [the original](https://github.com/lordnordic-debug/StradaOS). Please do not report problems with this version there: it is not theirs. Paid themes stay paid, and belong to the original author.

## Credits

[StradaOS](https://github.com/lordnordic-debug/StradaOS) by lordnordic-debug, GPL-3.0; this fork keeps the same [license](/LICENSE). Maps, places and speed limits © OpenStreetMap
contributors, ODbL. Battery level request from [OBDb](https://github.com/OBDb/Honda-Accord-Hybrid), CC BY-SA 4.0. Recordings in the SUV's arrival
sound: [credits](/car/arrive/sounds/CREDITS.md). Car makers' names
are trademarks of their owners. Not affiliated with any car maker, Dasaita, Google or the StradaOS author.
