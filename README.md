<p align="center"><strong>English</strong> · <a href="README.ru.md">Русский</a></p>

<p align="center">
  <img src="assets/drop.png" width="200" alt="DropBuddy, a water drop with big glossy amber eyes">
</p>

# DropBuddy

**A water reminder for Wear OS with a face.** Enter your weight, height and age once. DropBuddy works out how much water you need today, splits it into glasses and spreads them evenly between waking up and going to bed. A little glass drop with big amber eyes fills up as you drink, looks up thirstily when a glass is due and dozes off at night.

[**⬇ Download APK**](https://github.com/iachimciucprojects-netizen/DropBuddy/releases/latest/download/DropBuddy-0.1.2.apk) · [**Install**](#install) · [**Report an issue**](https://github.com/iachimciucprojects-netizen/DropBuddy/issues/new)

<p align="center">
  <img src="assets/screens.png" width="900" alt="Thirsty drop, happy drop after a glass, half-full drop, today's plan">
</p>

From the same family as [WristEyes](https://github.com/iachimciucprojects-netizen/WristEyes) and [Air Move](https://github.com/iachimciucprojects-netizen/AirMove). Works fully offline, no account, no phone app.

## How it works

| On the watch | What happens |
| --- | --- |
| Tap the drop | One glass counted: happy eyes, a splash and a short buzz |
| Hold the drop | Undo the last glass |
| Scroll / turn the crown | Today's date, ml drunk, glass size, interval and the plan for the day |
| Reminder | At each planned time, if you're behind, the watch buzzes; tap **"Выпил ✓"** in the notification to count it |

The drop's mood follows your day: open eyes and a smile when you're on track, eyes up and a little "o" mouth when a glass is due, sleepy eyes after bedtime, and a big smile when the goal is done.

## How the goal is calculated

- **Weight and age:** 35 ml per kg under 30, 32 ml per kg from 30 to 55, 30 ml per kg after 55.
- **Height:** if weight is above BMI 27 for your height, only half of the extra kilograms count.
- **Today's date:** June–August adds 10%. The counter resets every day; the "water day" starts at 04:00 so a late evening still counts as today.
- The goal is rounded to 50 ml and kept between 1.2 and 4.5 litres, then divided by your glass size (100–1000 ml).
- **Schedule:** first glass 15 minutes after waking, last one an hour before bed, the rest evenly in between (for example every 1 h 22 min).

This is a friendly habit helper, not medical advice. Ask a doctor if you have kidney or heart conditions or a fluid limit.

## Settings

Weight, height, age, glass size, wake-up time, bedtime and reminders on/off. Change each value with − / + or the crown. Settings open on first launch. **Reset today** clears today's glasses (tap twice to confirm).

## Install

**Easiest:** [download DropBuddy-0.1.2.apk](https://github.com/iachimciucprojects-netizen/DropBuddy/releases/latest/download/DropBuddy-0.1.2.apk), turn on Wi-Fi debugging on the watch (Settings → Developer options) and run:

```sh
adb install -r DropBuddy-0.1.2.apk
```

No computer? Install it from your phone with an app such as Wear Installer or Bugjaeger.

**From source:** open the project in Android Studio (Android SDK 36) and run it on a Wear OS watch, or:

```sh
git clone https://github.com/iachimciucprojects-netizen/DropBuddy.git
cd DropBuddy
sh ./gradlew :app:installDebug
```

Needs Wear OS 3+ (Android 11+). Tested on TicWatch Pro 5 (Wear OS 4). For reminders on the exact minute, allow alarms: `adb shell appops set com.dropbuddy SCHEDULE_EXACT_ALARM allow` (otherwise Android may deliver them a few minutes late).

## Code

Everything is plain Kotlin with Canvas drawing, no libraries: [Water.kt](app/src/main/java/com/dropbuddy/Water.kt) (goal and schedule), [DropView.kt](app/src/main/java/com/dropbuddy/DropView.kt) (the character), [Reminders.kt](app/src/main/java/com/dropbuddy/Reminders.kt) (alarms and notifications). Your data stays on the watch.

[MIT License](LICENSE)
