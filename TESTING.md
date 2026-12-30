# Testing

What really ran, and what did not. Add a row when you test something. Never write "passed" for something you did not run.

## Version 1.6 (R5 Health Connect), 29 December 2026
Unit tests 98 of 98 and screen tests 16 of 16 passed. `lintDebug` (0 errors, 88 warnings) and `assembleRelease` finished for the first time.

By hand on the emulator, with made-up data written into its real Health Connect by a temporary helper (removed afterwards, data deleted): Connect through Android's window; steps 4,234 and 8,765, 7 hours of sleep, weight and a strength session appeared; the gym task ticked itself "from Health Connect"; the removed tick stayed removed after a refresh and was suggested instead; one permission removed showed "Not connected"; privacy screen opened; forced background job synced; page checked with 200% text in dark theme; no crash. Steps and sleep were empty until the writing app was on Health Connect's priority list; the page now says so.

Not tried: a real phone or watch, distance, heart rate and blood pressure values, older-data permission, two apps writing steps.

The fake source in `HealthTest.kt` covers: no permission, some, removed, no data, late data, midnight, a failed sync, tick once, wrong type, typed values win, backup.

## Version 1.5, 29 December 2026
Unit tests 87 of 87 and screen tests 16 of 16 passed. By hand on the emulator (date set to April 2027): long multi-line day note kept after a restart; task note and attached PDF shown in the Day view; Copy and Share keep line breaks; alarm rang on the alarm channel at the task's start time; reminder and alarm sounds changed in the app; test alarm played; quarter view opened; "Progress" tab label whole at 200% text; late reminder says "Time for". No crash in logcat. Android's own sound page could not be used on the emulator: its sounds never finish downloading without internet.

Not tried: hearing the sound (no one listening), opening an attached file in another app, attached files after a restore, the alarm on a locked real phone or through silent mode, TalkBack.

## Full test pass by hand, 29 December 2026 (version 1.4)
Emulator (API 37), fresh install, date set to April 2027, made-up entries. Unit tests 81 of 81 and screen tests 16 of 16 passed. No crash in logcat. The emulator's earlier app data was put back afterwards.

| Area | Result |
| --- | --- |
| First launch pages | Passed |
| Today: tick, undo, good day, run, kolam, encouragement, tick due tasks, busy day | Passed. Wording fault: "Run: 1 good days" |
| Ticks kept after closing the app | Passed |
| Water, steps, sleep; future day is read only | Passed |
| Day note with several lines | **Failed**: line breaks dropped, cut at 300 characters |
| Unplanned spending | Passed |
| Progress: Day, Week, Month, Year | Passed. No Quarter view |
| Goals: week, half-year, quarter, year, rewards; Reviews list and quarter review opened | Passed |
| Plan: change a task's title and save; time off add; prep, free time, years, Customise, My week open | Passed |
| Money: pay and spending | Passed: 1,000 − 50 − 25 = 925 |
| Reminder on time, Snooze 10 min, end-of-task reminder, Done on the notification | Passed. A snoozed "Get ready" keeps its old words |
| Reminders after a restart, app not opened | Passed: set again about 2 minutes after start-up |
| Dark theme with 200% text: Today, Plan, Progress, Goals | Passed except the tab label "Progre" |
| Rotation at 200% text: Today | Passed, little room but it scrolls |
| Attach a file, alarm-style reminder, time-of-day greeting, AI coach | Not in the app |

After several restarts the emulator screen drew scrambled once; another restart fixed it.

Not tried: TalkBack, a real phone, loans, savings and the Money lock, backup and restore (passed earlier the same day), editing inside Customise, own plan file, a new year, removing time off, whether Copy fills the clipboard.

## Latest automatic results
Version 1.4, 29 December 2026: 81 of 81 unit tests and 16 of 16 screen tests passed. The encouragement card was seen by hand with a good day and a reached goal weight; the partial-weight, week and quarter messages are covered by unit tests only. A week goal was added and ticked by hand, and its message showed on Today. By hand on the emulator with the empty build: added free time and saw the outside-free-time and overlap warnings, added tasks in My week and saw them on Today, added a step goal, entered test pay, a payment and a loan in Money. With the other build: a fresh install filled in the plan by itself, and the yearly review opened. Not tried by hand: the steps chart with data, interests and treat, prep ticks, the Money lock, spending and savings, filling in a review, large text, TalkBack, a real phone.

Version 1.3, 29 December 2026: 64 of 64 unit tests and 7 of 7 Today screen tests passed. By hand on the emulator (date set to April 2027): added a goal with a reason and saw it, ticked it and saw the card; earned a one-day test reward, saw its card, dismissed it, and it stayed gone after a restart. Not tried: animations turned off, large text, TalkBack, a real phone.

Version 1.2, 29 December 2026: 61 of 61 unit tests and 7 of 7 Today screen tests passed. By hand on the emulator: updated over the previous version with data kept, entered water and steps, restarted, saw them on Today and in Progress. Not tried: typing steps, sleep, the new settings, large text, TalkBack, a real phone.

Older results:
29 December 2026, on the current code (with customisation).

| Check | Result |
| --- | --- |
| Build of the app and test APKs | Passed |
| Unit tests | 60 of 60 passed (after the half-year view in Goals) |
| New backup tests (backup date in the file, notification-asked kept on restore) | Failed before the fix (2 of 2), passed after, 29 December |
| New step-goal renewal tests (start over, keep going) | Failed before the fix (2 of 2), passed after, 29 December |
| App launched on the emulator after the change | Today opened, no crash in logcat, 29 December |
| Repository split, re-check | 55 of 55 unit tests passed, debug APK built, Today opened on the emulator with no crash in logcat, 29 December |
| Today screen tests, emulator (Pixel 10, API 37) | 7 of 7 passed, including the fast double tap |
| Plan screen tests, emulator (Pixel 10, API 37) | 2 of 2 passed: Change task opens, Cancel closes, Save keeps a new title |
| Progress screen tests, emulator (Pixel 10, API 37) | 5 of 5 passed: tap a day opens the Day view, food/log/note/waist show, day arrows move one day, month weight chart shows the start-to-goal line ending on the goal date, month totals show average waist (29 December) |
| App launched after the goal date change | Today and Progress Month opened on the emulator with no crash in logcat, 29 December |
| Waist change checked in the installed app | Day view shows Waist (in) as "No data" when missing; Month totals show Average waist; no crash in logcat (29 December) |
| Goals screen tests, emulator (Pixel 10, API 37) | 1 of 1 passed: half-year section shows its dates, days left and targets (29 December) |
| Half-year view checked in the installed app | Goals shows "First half of 2027", days left until 30 Jun 2027, good days 0 of 146, strength 0 of 74, DSA 0 of 100 and SQL 0 of 50; no crash in logcat (29 December) |
| Day view checked in the installed app on the emulator | Day/Week/Month/Year chips show; tapping 4 January opened the Day view with ticks, food, totals and task list; no crash in logcat (29 December) |
| Lint | Never run. It crashes (Android plugin 8.5.0 with Java 25) |
| Release build | Fails: the same crash, in its lint step (`lintVitalAnalyzeRelease`) |

## Baseline, 29 December 2026
Taken before any new feature work. Compare against this.

| Item | Value |
| --- | --- |
| Unit tests | 44 of 44 |
| Today screen tests | 6 of 6 |
| Debug APK | 35.7 MB (35,696,075 bytes) |
| Release APK | 22.1 MB (22,063,016 bytes), unsigned, so it cannot be installed. Built by skipping the crashing lint step with `-x lintVitalAnalyzeRelease -x lintVitalReportRelease -x lintVitalRelease`. About 20 MB is code |
| Features | See Completed and Partial in [PROGRESS.md](PROGRESS.md) |
| Known issues | See Known problems in [PROGRESS.md](PROGRESS.md) |

## How to run
In PowerShell, in the project's top folder:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
```

Screen tests, on the emulator only:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb -s emulator-5554 shell input keyevent KEYCODE_WAKEUP
& $adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk
& $adb -s emulator-5554 install -r -t app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
& $adb -s emulator-5554 shell am instrument -w -e class com.example.buildit.TodayScreenTest com.example.buildit.test/androidx.test.runner.AndroidJUnitRunner
```

**Never run `connectedDebugAndroidTest`, or tests from Android Studio, on the user's phone.** They can uninstall the app afterwards, and that deletes all data. This happened on the emulator on 29 December.

## What the automatic tests cover
| File | Tests | Covers |
| --- | --- | --- |
| `PlanImportAndRulesTest.kt` | 6 | 363 days, 3,210 tasks, plan facts, good day, run, totals, targets |
| `DomainRulesTest.kt` | 26 | Run over New Year and time off, pace, edits, overlap, renewal, half-year targets, reviews due, averages, waist average, day meal totals, weight goal line with goal date, reminder times |
| `DataTest.kt` | 18 | Stopped import, upgrade from version 1, edits, home training, renewal, backup and restore of every table, damaged files, alarms, time zone, Done and Snooze |
| `CustomiseTest.kt` | 9 | Ticks from a date, reset, meal and workout edits, title edits, backup and renewal of customisation, step goals carrying into next year, own plan files |
| `ExampleUnitTest.kt` | 1 | Template only |
| `TodayScreenTest.kt` | 7 | Tick, undo, undo of an untick, fast double tap, busy day, good day, editing yesterday |
| `PlanScreenTest.kt` | 2 | The Change task window opens, Cancel closes it, Save keeps a new title |
| `ProgressScreenTest.kt` | 5 | Tapping a day opens the Day view, it shows ticked meals and the day log/note/waist, day arrows move one day, the month weight chart shows the start-to-goal line ending on the goal date, and month totals show average waist |
| `GoalsScreenTest.kt` | 1 | The half-year section shows its dates, days left and targets |

Not covered by any automatic test: the rest of the Progress screen (Week, Month and Year), the rest of Goals, Reviews and Settings, and the rest of the Plan screen.

## Checks by hand on the emulator
| Check | Result |
| --- | --- |
| All four tabs, Settings and My years open and look right | Passed, 28 December |
| Make the 2028 plan and remove it | Passed, 28 December |
| Update over an older version keeps the setup | Passed, 28 December |
| Test reminder with the app closed | Passed, 28 December |
| "Change task" opens; Back returns to Plan | Passed, 29 December |
| "Change task": Cancel returns to Plan | Passed, 29 December (reported by another agent) |
| Save a backup, clear the app, restore it with the file picker | Passed, 29 December. All 11 tables and all settings identical |
| Change a task's length and save | Passed, 29 December |
| Skip, add and restore a task | Not done |
| Time off: add and see on Today | Passed, 29 December |
| Time off: remove | Not done |
| Prep and shopping opens | Passed, 29 December |
| Prep: Copy | Not done |
| Finish a weekly review | Passed, 29 December |
| Write half a review, close the app, come back | Not done |
| Progress: month and year | Not done |
| Dark theme, 200% font, rotation | Not done |
| Done and Snooze on a real notification | Not done |
| Reminders after a restart | Not done |
| TalkBack | Not done |
| B icon in the phone's app settings | Passed, 29 December |
| Customise: change the ticks for a good day and save | Passed, 29 December |
| My week: open a task, change its note | Window and change shown, 29 December. That it repeats is covered by unit tests |
| Save the plan as a file and load it as 2028 | Passed, 29 December. Seen under My years. The end-date fix made afterwards is covered by a unit test only |
| Customise: meals, workouts, lists, targets, rewards, reset | Screens built; editing them not tried by hand (rules covered by unit tests in part) |
| Update the Xiaomi over the earlier version | Not done |

On 28 December "Change task" was drawn but stayed invisible, and taps reached the screen behind. The emulator had run for 12 hours. It has worked since the restart. The cause was not proven, so check it on the phone.

## Xiaomi checklist (for the user)
29 December 2026: the app was installed on a phone. No steps have been reported done yet. Use made-up entries for the checks. Installing the new version over the old one is safe because there is no real data yet, but still do not uninstall the app. On 29 December the user asked to check everything on the emulator instead of their Xiaomi.

1. Install the app and open it. You should see the countdown, or day 1 from 4 January.
2. Look for the **B** icon on your home screen.
3. Tap **Plan**, then any task. A window called "Change task" should open. Tap **Cancel**.
4. Open it again, change the time and tap **Save**. The new time should show in Plan.
5. In the app, open **Settings**. If it says notifications are off, tap **Turn on** and allow them. Then open **Reminders not arriving?** and follow both steps. Tap **Send a test reminder in 1 minute** and lock the phone. Then restart the phone and do it again.
6. In **Settings > Backup**, tap **Save backup**. Change something, tap **Restore** and choose the file. The change should be gone.
7. Try dark mode and the largest font, and turn the phone sideways.

For the new version: once real data has been entered, tap **Settings > Save backup** before installing it. Then install it over the old app. For now there is no real data, so the backup step is not needed yet.

8. Tap **Plan > My week**, pick a day, tap a task, change something and tap **Save**. Look at the same weekday one week later.
9. Tap **Plan > Customise**. Change one thing in each box and check that it shows in the app. **Reset to the original** undoes it.

Tell the agent what you saw at each step, also when it worked.
