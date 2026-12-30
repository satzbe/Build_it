# Changelog

Completed changes, newest first. Add a line in the same job as the change.

## 30 December 2026
- Version 1.7: how-it-works page, "See day 1", tasks higher on Today, water goal in ml, sleep by bed and wake time, suggestions from age, height, weight and activity, and set-up from one file.

## 29 December 2026
- Version 1.6: Health Connect (read only) with automatic training ticks. Database version 4. Android build plugin 8.9.3, which also fixed lint and the release build.
- Version 1.5: long day notes, a note per task, attached files, copy or share the day; alarm-style reminders and a sound picker; greeting by time of day; quarter view. Fixed "1 good days", the cut tab label at large text, and the wording of late reminders.
- Documents only: full test pass by hand recorded, missing requests added as R18 to R22, new known problems listed. No app code changed.
- Version 1.4: weight and daily-step goals that tick themselves; free time with warnings and a suggested start; a list of things I enjoy; a tickable prep list; step-goal days and a steps chart; reviews against targets and a fuller yearly review with 3 goals for next year; a Money screen (pay, fixed payments, spending, loans, savings, optional lock); and a second build with an empty plan.
- Own goals for this week and this month.
- Today shows kind words when a day, week or quarter goal is close or reached, when weight moves towards the goal, and one quote a day.
- Removed unused texts and colours, old source copies and old app files.
- Version 1.3: "Why this matters" shows only for goals that are slipping; a kolam card celebrates a ticked goal and a newly earned reward.
- Version 1.2: water, steps and sleep entered by hand on Today, goals for water and sleep, averages in Progress, and a switch to hide calorie numbers. Database version 3; older data is kept.
- Added the MIT licence and a download link in the README.
- Version 1.1 (version code 2). Phone file: `releases/BuildIt-1.1.apk`.
- Goals: added the half-year view, adding up the quarters in January to June or July to December.
- Progress: waist now shows in the Day view and as an average in Week, Month and Year totals. Missing waist stays "No data".
- Progress: the dashed weight line now ends on the goal date at the goal weight and is clipped to the shown days. Without a goal date it still runs across the shown days.
- Progress: weight chart now draws the dashed target line from start weight to goal weight.
- Progress: new Day view with ticks, food against the plan, strength, study minutes, problems, weight, spending and note. Tapping a day in Week or Month opens it, and arrows move one day.
- Internal: split `data/PlanRepository.kt` into `PlanCustomStore`, `PlanFileStore` and `PlanMapping`. No behaviour change.
- Tests added on the emulator: the fast double tap in Today, and the Plan "Change task" window (open, Cancel, Save a new title).
- Fixed: step goals changed in Customise now carry into the next year, the same way the plan's own goals do.
- Fixed: a restored backup keeps the phone's own "notifications already asked" state, so a fresh install asks for notifications again.
- Fixed: every backup file now records its own backup date, so restoring the first backup no longer shows "No backup yet".
- Customisation: My week, a Customise screen, a note on each task, and saving or loading your own plan file. Database layout unchanged.
- Fixed: changing only the time of a renamed task no longer brings back the old name.
- Coding standards added to `AGENTS.md`. This changelog started.
- Backup and restore checked by hand on the emulator with made-up data.
- App audit: findings added to the requirements, architecture and progress files.
- Project documents written for any agent. Time off and yearly-plan rules added to `app/AGENTS.md`.
- Fixed a fast double tap in Today that could tick again instead of unticking (done by another agent).

## 28 December 2026
- Finished Steps 1 to 4: plan data and rules, Today, first launch, Settings, reminders, backup and restore.
- Added yearly plans (renew, keep old years), time off, and the main parts of Plan, Progress, Goals and Reviews.
- Database version 2, with a migration from version 1.
- New icon with the letter B. Compose updated to BOM 2024.12.01. More space between wrapped buttons.
