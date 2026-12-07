# Timekind design

Each tab has one primary reading and one clear action. Use Solar Bold Duotone icons, connected controls, and short labels. Follow the phone’s colors by default. Moss and Violet are optional.

## App

- **Clock:** one digital time, a short date, the next alarm, and world clocks. Compare uses a date and handles skipped and repeated local times.
- **Alarm:** a quiet next-alarm ticket and separate edit and switch controls. Dithered bell echoes appear only when an alarm rings. Stop and Snooze remain easy to find.
- **Timer:** edit hours, minutes, and seconds on one rail. In-app presets start immediately. A widget preset only fills the rail; Start confirms it.
- **Stopwatch:** keep the readout and controls above the lap list. Show split and total, with the fastest lap marked.
- **Settings:** Appearance, Sound & haptics, and Credits. Show setup help where there is an action to take.

## Widgets

Clock uses host-rendered time and adds Home time at wider sizes. Next alarm shows Timekind’s next registered alarm. Timers provides two clearly labeled preset targets.

## Previews

Open these in a browser. They use sample data and simulate Android behavior.

- [App and widgets](previews/wireframe.html)
- [Timer Number Rail](previews/alarm-timer-options.html) — choose **A / Number rail**. The Alarm alternatives on this page are exploratory.
- [Ringing Wake Signal](previews/index.html)

## Verification

The Pixel 8 check covered the four tabs, Settings, the Alarm editor, and both widget preset routes. Real widget placement, locked alarm delivery, and TalkBack still need device checks.

The Gradle unit tests cover alarm rules, time-zone comparison, timer state, and stopwatch timing. Run `python3 checks/palette.py` and `python3 checks/widget_layout.py` for the palette and widget size checks.