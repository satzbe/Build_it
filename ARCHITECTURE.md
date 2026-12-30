# Architecture

How the app is built today. Paths are relative to `app/src/main/java/com/example/buildit/` unless they start with `app/`.

## Overview
One `app` module, Kotlin, Jetpack Compose, Material 3. One activity. Objects are created by hand in `AppContainer.kt`; there is no Hilt.

```
ui/ (screens + ViewModels)      reminders/ (alarms, notifications)
            \                      /
             data/PlanRepository.kt  ---uses--->  domain/ (plain Kotlin rules)
              /              \
   data/db/ (Room)      data/UserSettings.kt (DataStore)
```

| Folder | Holds |
| --- | --- |
| `domain/` | Every rule and calculation. No Android imports |
| `data/` | Repository, plan import, renewal of the plan library, backup, settings |
| `data/db/` | Room entities, DAOs, database, migration |
| `reminders/` | Scheduler, receivers, notifications, daily worker |
| `ui/<screen>/` | Screens with their ViewModels |
| `ui/common/` | `LoadViewModel`, shared components |

## Startup and import
1. `BuildItApplication` creates `AppContainer` and connects `repository.onScheduleChanged` to `ReminderScheduler.reschedule`.
2. `MainActivity` stores the first-use date, reschedules reminders and starts `RescheduleWorker`.
3. The first call to `PlanRepository.plans()` runs `PlanImporter`, once, behind a mutex.
4. The importer reads both files in `app/src/main/assets/` in one transaction and sets the `imported` metadata key last.

## Data flow
- `PlanRepository` is the only reader and writer of plan and user data. `BackupManager` is the one exception.
- Every write increases `repository.changes`. ViewModels listen and reload, so a tick from a notification also updates an open screen.
- Writes that affect alarms also call `onScheduleChanged`.
- `days(from, to)` joins the plan, edits, ticks, logs, corrections and time off into `DayData`. `facts(from, to)` turns that into `DayFact`, and `PeriodStats` adds it up. All screens use these, so their numbers agree.
- Most ViewModels extend `LoadViewModel` (Loading, Failed, Ready). Today has its own `TodayUiState` (Loading, Error, Empty, Content).
- Heavy work runs on `Dispatchers.Default`.

## Database
Room, file `buildit_database`, version 4, 12 tables. Dates are `yyyy-MM-dd` text and times are `HH:mm` text.

| Table | Key | Purpose |
| --- | --- | --- |
| `plans` | `id` (first day) | One yearly plan, with its library as JSON |
| `plan_days` | `date` | Warm-up flag and ticks needed |
| `plan_tasks` | `date`, `id` | Planned tasks. Deleted together with their day |
| `user_plan_edits` | `date`, `taskId` | Changed, skipped and added tasks. A lasting edit is one row per day |
| `task_ticks` | `date`, `taskId` | Done, did it differently, source |
| `problem_corrections` | `date`, `taskId` | Corrected DSA and SQL counts |
| `day_logs` | `date` | Busy day, weight, waist, note, unplanned spending in paise |
| `time_off` | `date` | One row per day off |
| `goals` | `id` | Must-finish items, per plan and quarter |
| `reviews` | `id` (`type:end`) | Answers and drafts |
| `app_metadata` | `key` | `imported`, `goals_seeded:<plan>`, `custom:<plan>` |

**Migration 1 to 2** (`MIGRATION_1_2`): adds `plans`, `time_off` and `reviews`, moves `plan_library` into `plans`, adds columns to `goals` and `user_plan_edits`. Saved layouts are in `app/schemas/`.

**Adding a table or column:** raise `VERSION`, write a migration, register it in `getDatabase`, add a test beside `upgradeFromVersionOneKeepsEverything`. Give each new required column a database default, because older backups do not contain it.

## My changes to a plan
`data/PlanCustom.kt` holds one JSON record per plan under `custom:<plan>`. `PlanRepository.plans()` lays it over the untouched plan library, so every screen reads the changed values. Rewritten workouts replace task text from today on. Task edits stay in `user_plan_edits`. Backups include both. `PlanCustomStore` writes and resets that record; `PlanRepository.customise` and `resetCustom` pass through to it.

`data/PlanFile.kt` is the plan file (`format` = `buildit-plan`, version 1: title, library, days). It is checked in full, moved by whole weeks to after the last plan, and saved in one transaction. `PlanFileStore` exports, reads and adds files; `PlanRepository.exportPlanFile`, `readPlanFile` and `addPlan` pass through to it. `data/PlanMapping.kt` turns task and edit rows into the plain shapes the app uses, and back.

Database version 3 adds `steps`, `waterGlasses` and `sleepHours` to `day_logs` (`MIGRATION_2_3`).

Rewards already celebrated are kept in `app_metadata` under `celebrated:<plan>`, so backups include them.

`data/ExtrasStore.kt` keeps free time (`free_time`), interests (`interests`), ticked prep items (`prep:<monday>`), next year's goals (`next_goals:<year>`) and money (`money`) as JSON rows of `app_metadata`. Money rules are in `domain/Money.kt`; the screen is `ui/money/`, with an optional lock using the phone's fingerprint or PIN.

Day notes use `day_logs.note`. Task notes and file links are `journal:<date>` and alarm choices `alarm_tasks` in `app_metadata`, so backups include them. Picked sounds are in the `sounds` preferences; each sound gets its own notification channel (`reminders/Sounds.kt`, `Notifications.kt`).

## Health Connect
`data/health/`: `HealthSource` (tests use a fake), `HealthConnectSource` (read only), `HealthSync` (saves daily rows in `health_days`, then ticks training once, remembered as `hc_ticked:<date>:<task>`) and `HealthSyncWorker` (every 3 hours if allowed). Database version 4 (`MIGRATION_3_4`), now 12 tables. Typed values in `day_logs` win; see `DayData`. `ui/health/` holds the settings page and the privacy screen.

## Builds
`debug` carries the plan in `app/src/main/assets`. `clean` is the same app with the empty plan in `app/src/clean/assets`.

## Settings
`UserSettingsRepository`, DataStore file `user_settings`: start and goal weight, goal date, calorie level, first-launch done, reminder style, train at home, notification asked, first-use date, last backup date. Calories are kept at 2000 or more when saved.

## Yearly renewal
- `PlanRenewal.kt` maps each new date to an old date with the same weekday, then applies lasting edits. `LibraryRenewal.kt` moves step goals, quarters, targets and the diet break.
- A year that starts on Friday to Sunday gets its full week 1 on the Monday after.
- Problem totals for the new quarters are counted from the new days, so they can be reached.
- `PlanRepository.renew` saves everything in one transaction. The new plan ends on 31 December.

## Reminders
- `ReminderPlanner` (pure Kotlin) decides what and when. `ReminderScheduler` sets exact alarms for the next 48 hours only, and first cancels the ones it set before.
- Rescheduled on app start, restart, app update, time or time zone change, plan and tick changes, and once a day by WorkManager.
- When an alarm fires, `ReminderPresenter` reads the plan again, so a ticked task stays quiet.
- With no alarms set, check the date first: more than 48 hours before the first plan day, zero alarms is correct.

## Backup file
JSON with `format` (`buildit-backup`), `version` (database version), `date`, `settings` and `tables`. `BackupManager` reads the table list from the database, so new tables are included without code changes. Restore refuses damaged or newer files and changes nothing in that case. The file is not encrypted and holds health and money entries.

A future migration that renames or moves a table must also teach restore to read the older layout. Restore copies tables by name and does not run migrations.

## Navigation
Navigation Compose, in `MainActivity.kt`. Tabs: `today`, `plan`, `progress`, `goals`. Progress has Day, Week, Month and Year; tapping a day opens its Day view inside Progress. Pages: `settings`, `reminderhelp`, `prep`, `timeoff`, `years`, `reviews`, `review/{id}`. The first-launch pages show until setup is done.

## Permissions
Vibrate, notifications, start after restart, and `USE_EXACT_ALARM` (must be reviewed before any Play release). Health Connect read permissions only. No internet permission. `allowBackup` is off.

## Integrations
Health Connect (below). Planned:

| Integration | Where | Notes |
| --- | --- | --- |
| AI coach | `coach/` | Behind an interface. Adds the internet permission |

## Versions
The source of truth is `gradle/libs.versions.toml`. On 29 December 2026: Gradle 9.6.0, Android plugin 8.9.3, Kotlin 2.0.21, KSP 2.0.21-1.0.25, Compose BOM 2024.12.01, Room 2.6.1, Navigation 2.7.7, WorkManager 2.9.1, DataStore 1.1.1. minSdk 34, compileSdk and targetSdk 36.

## Limits and risks (audit, 29 December 2026)
Nothing here is broken today unless it says so. Fix each when you next work in that area.

| Finding | Where | Why it matters |
| --- | --- | --- |
| 743-line screen file | `ui/today/TodayScreen.kt` | Hard to change safely. Split before adding to Today |
| Task ids `start` and `close` switch on features, and weight and waist start at fixed numbers | `TodayScreen.kt`, `ReminderPlanner.kt` | A task the user adds cannot get these features |
| Screen writes have no error handling | `ui/common/LoadViewModel.kt`, `TodayViewModel.kt` | A failed write would probably close the app instead of showing a message. Not tested |
| Unreadable task steps become an empty list | `data/PlanMapping.kt` (`toTask`) | A silent failure |
| Only Today and Plan have screen tests | `app/src/androidTest/` | Changes to other screens are unprotected |
| Code shrinking is off, so about 20 MB of the 22 MB release app is code | `app/build.gradle.kts` | Turning on R8 should make it much smaller. It needs signing, keep rules and a full retest |

### What an adaptive daily planner would need
- The plan is stored as fixed, dated tasks with fixed times. Daily context (place, work arrangement) has nowhere to go. It should be a separate layer, like `user_plan_edits`, so the yearly plan stays unchanged.
- A tick is done or not done, keyed by date and task. It stores when it was ticked, but no start time, duration, partial or skipped state. These need a migration.
- A task moved to another day would lose the link to its tick.
