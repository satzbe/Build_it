# Build it

**Turn a year-long plan into a few taps a day.**

**[Download the app (version 1.7, 35 MB)](https://github.com/satzbe/Build_it/raw/master/releases/BuildIt-1.7.apk)** for Android 14 or newer. It has your own plan inside. This repository is public. See [how to install it](#install-it-on-a-phone).

## Why it exists

Big goals are easy to set and hard to keep. A year of exercise, study or better eating usually fails in the daily details: deciding what to do next, keeping count, and giving up after a missed day.

Build it removes that work. The plan is decided ahead, so each day you only open the app, see what is next and tick it off.

- **Few taps.** Most days need nothing but ticks.
- **No guilt.** One missed day does not break your run. There are no red "failed" labels.
- **Your plan, your way.** Change tasks, rules, targets, meals and workouts, or load your own plan.
- **Private and offline.** No account, ads or tracking. Your entries stay on your phone unless you save a backup file elsewhere.
- **Year after year.** When a plan ends, make the next one and keep your history.

## What you can do

- **Today:** see what to do now, tick it off, switch to a shorter list on a busy day, and record water, steps, sleep, notes and measurements.
- **Health Connect:** steps, sleep, weight and exercise from your other apps, read only. A fitting workout ticks itself.
- **Day notes:** type or paste your whole workout, food and snacks, add a note or a file to a task, then copy or share the day.
- **Plan:** look through the weeks, change your usual week, and mark time off.
- **Customise:** set what counts as a good day, targets, rewards, meals, workouts and lists. Reset to the original at any time.
- **Progress and goals:** see your day, week, month, quarter and year, set your own week and month goals, and write short reviews.
- **Encouragement:** a greeting for the time of day, kind words when you are close or done, and one quote a day.
- **Money:** pay, fixed payments, spending, loans and savings, with an optional lock.
- **Reminders:** key tasks only, every task, or none. Pick the sound, and let chosen tasks ring like an alarm.
- **Backup:** save everything to a file and restore it later.

## The starter plan

The app comes with a one-year plan starting 4 January 2027, covering exercise, study, meals and a daily close. Treat it as an example and change it to suit you. It is not medical advice.

Not made yet: an AI coach.

## Install it on a phone

1. On the phone, [download BuildIt-1.7.apk](https://github.com/satzbe/Build_it/raw/master/releases/BuildIt-1.7.apk).
2. Open the file and tap **Install**. If the phone asks, allow installs from your browser.
3. If reminders do not arrive, open **Settings > Reminders not arriving?** in the app.

To update, install the new version over the old one. Uninstalling deletes your data.

## Set up in one go

1. In an app that is already set up, open **Settings > Backup > Save backup**.
2. Copy the file to the new phone, for example to **Downloads**.
3. Install [BuildIt-1.7-empty.apk](releases/BuildIt-1.7-empty.apk). On the first screen tap **I have a setup file**, choose the file, then **Load**.

Loading replaces everything in the app. The file holds your health and money entries, so never add it to this repository.

## Build it from the code

You need Android Studio with the Android 16 (API 36) SDK. The first build needs the internet. Open the folder, click **File > Sync Project with Gradle Files**, choose a phone and press **Run**.

From a terminal on Windows:

```
gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

It is written in Kotlin with Jetpack Compose, and stores its data with Room.

## Documents

| File | What it is for |
| --- | --- |
| [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) | What the app must do |
| [ARCHITECTURE.md](ARCHITECTURE.md) | How it is built |
| [PROGRESS.md](PROGRESS.md) | Current status and next step |
| [TESTING.md](TESTING.md) | Test results and how to run tests |
| [CHANGELOG.md](CHANGELOG.md) | What changed |
| [AGENTS.md](AGENTS.md) | Coding standards |

## Licence

[MIT](LICENSE). It comes with no warranty.
