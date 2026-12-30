# Product requirements

What Build it must do, and how far each part is. Live status and next action: [PROGRESS.md](PROGRESS.md). The original step texts, with full wording: [android-studio-prompts.md](android-studio-prompts.md). Coding rules: [app/AGENTS.md](app/AGENTS.md).

## Vision
An offline Android app. It turns a ready-made yearly plan into daily ticks, shows progress, and helps the user stay on plan. When a year ends, the plan is renewed and the old year is kept.

Routines are easier to keep when they are light. So most days must be only taps, and fewer taps beats more features.

## Principles
- Works offline, with no login, ads or analytics. Only the future AI coach may use the internet.
- Short, plain English. No guilt and no red "failed" labels.
- Health, money and notes stay on the phone, except in a backup file the user saves.
- The imported plan is never changed. The user's edits are stored beside it.
- One person, one phone. Google Play is out of scope.
- A second build with an empty plan is for people who make their own.

## Status words
- **Done**: the code exists. What was tested is in [TESTING.md](TESTING.md).
- **Partial**: usable, with the listed parts missing.
- **Not built**: no code.

## Exact rules
| Rule | Value |
| --- | --- |
| Good day | 6 ticks, or all 3 busy-day tasks. "Did it differently" counts fully |
| Warm-up day (before 4 January 2027) | 2 ticks. Never in totals or the run |
| Run | Good days going back from today. One miss does not break it and is not counted. Two misses in a row end it. Today is never a miss before midnight |
| Time off | Does not count or break the run. A good day during time off still counts |
| Run across years | Continues from one yearly plan into the next |
| Totals | `studyMin`, `dsa` and `sql` count only when the task is ticked. The user can correct problem counts |
| Calories | 2300, 2150 or 2000. Never below 2000 anywhere |
| Week | Starts on Monday |
| Past days | Ticks can be edited. The plan of a past day never changes |
| Future days | Can be viewed, not ticked |

## Requirements

### R1 Plan data and rules: Done (Step 1)
- Import 363 days and 3,210 tasks once, in one transaction. A stopped import leaves nothing behind.
- All calculations live in `domain/`.
- **Accept when:** the plan facts listed in Step 1 are covered by passing tests.

### R2 Today screen: Done (Step 2)
- Now card, task list, week strip, weight, Sunday waist, problem counts, unplanned spending, note, busy day, "Tick due tasks", 5-second undo, warm-up and countdown.
- Two first-launch pages that can be skipped.
- **Accept when:** six ticks survive a full close and reopen; rotation, dark theme and 200% font look right.

### R3 Reminders: Done (Step 3)
- Styles: key tasks (default), every task, off. 10 minutes before, and at the end if not ticked. Joined when 15 minutes or less apart.
- Done and Snooze 10 min on the notification. A Xiaomi help page and a test button.
- **Accept when:** the test reminder arrives on the Xiaomi with the phone locked, also after a restart.

### R4 Backup: Done (Step 4)
- One JSON file with every table and the settings. Restore checks the file, shows what it holds, asks, then replaces everything in one transaction.
- A reminder card after 14 days without a backup.
- **Accept when:** save, uninstall, install and restore brings everything back.

### R5 Health Connect: Done (Step 5)
- Read only: steps, distance, exercise, sleep, weight, heart rate, resting heart rate, blood pressure, calories burned.
- Each data type works alone. Missing data shows "No data", never 0. A typed weight, step count or sleep wins.
- A fitting exercise session of 20 minutes or more ticks the training task. A removed automatic tick stays removed. Another kind is only suggested.
- Settings > Health Connect: status per type, last sync, Sync now, Manage permissions, and separate requests for older data and background sync. Sync also on app open, on pull down on Today, and about every 3 hours if allowed.
- **Accept when:** yesterday's steps match the Health Connect app. Checked on the emulator with made-up data, not yet on a phone.

### R6 Progress: Done (Step 6)
- Built: day, week, month and year; totals against the period before; weekly targets; month calendar; year kolam; weight chart with a 7-day average and a dashed line from start weight to goal weight on the goal date (across the shown days when no goal date is set); waist in the Day view and as an average in Week, Month and Year totals. A tap on a day in Week or Month opens its Day view with ticks, food, workout, study, problems, weight, waist, spending and note.
- Step-goal days, average steps, water and sleep, and a steps chart in Month, from numbers typed on Today.
- **Accept when:** one week added up by hand matches the screen.

### R7 Goals: Done (Step 7)
- Built: half-year, quarter, week and year targets with pace (the half-year adds up its quarters); must-finish items to tick, edit, add and archive; "Why this matters" text; rewards list.
- "Why this matters" shows only for a goal that is slipping (its quarter is over, or a target of this quarter is behind). A card celebrates a ticked goal and each newly earned reward once.
- Weight and daily-step goals tick themselves. A step goal needs 3 filled days and uses the average of the last 7.

### R8 Planning: Done (Step 7)
- Built: week view; change time, length or title; skip; add; one day, future days or every weekday; overlap warning; restore original plan; prep and shopping list with Copy; time off; Gym or Home.
- Free time for each weekday, a warning outside it and on overlaps, and the nearest free start. A list of things I enjoy; after a good week Goals suggests one. Prep and shopping items can be ticked, fresh each week.
- **Accept when:** a moved task shows its new time in Today, Plan and the reminder.

### R9 Reviews: Done (Step 8)
- Built: weekly, monthly, quarterly and yearly reviews with numbers, three questions, tappable answers, saved drafts and a list. The weekly "what I will change" shows on Today.
- Average steps, sleep and water, and results against targets. The yearly review adds the kolam, first and last weight, goals finished and 3 goals for next year, which are added to the next plan.
- **Accept when:** a half-filled review is still there after closing the app.

### R10 Yearly plans: Done (added by the user)
- Each year is its own plan. A card appears from 30 days before the last plan ends.
- "Start from week 1" repeats the build-up. "Keep going at my level" repeats the last 13 full weeks.
- Weekdays always match. "This and future" and "every weekday" edits carry over; one-day edits do not. Unfinished goals carry over if chosen.
- Old years stay. A plan that has not started can be removed.
- Known limit: study topics are copied word for word.

### R11 Time off: Done (added by the user)
- Mark a date range for travel, illness or rest. No reminders on those days. Follows the time-off rule above.

### R12 Money: Done (Step 9)
- Monthly pay, fixed payments, quick spending, loans, savings goal, and one number: what is left this month.
- Whole paise in a `Long`, Indian grouping, optional phone lock. No example amounts.
- Opened from a card in Progress. Unplanned spending from "Close the day" is counted once.

### R13 AI coach: Not built (Step 10)
- Firebase AI Logic. The app must work fully without it.
- Health, money and notes are three switches, off at the start. The user can see exactly what is sent.
- The coach only proposes. Code checks each proposal, the user accepts, and it can be undone.
- Blocked until the user sets up Firebase and billing.

### R14 Final bug hunt: Not built (Step 11)
- All tests and lint, every screen in both themes, at 200% font and in both rotations, plus the break-it list in Step 11.

### R15 Customisation: Done (asked by the user, 29 December 2026)
- My week: change the usual Monday to Sunday; a change repeats every week. A task has a note or study topic.
- Customise: ticks for a good day (from today or day 1 on, earlier days unchanged), step goals, weekly and quarter targets, rewards, meals, workouts, Sunday prep and shopping lists.
- Reset to the original at any time. Meals can never take a day below the plan's 2,000 level.
- Own plan file: save a plan, edit it on a computer, load it as a later year. A bad file changes nothing.
- At renewal: targets, rewards, meals, workouts, lists and changed step goals carry over.
- Not covered: adding or removing meal slots or workout types in the app.

### R16 Water, steps and sleep: Done (asked by the user, 29 December 2026)
- Entered by hand for a day, beside the ticks; they never count towards a good day.
- Goals for water and sleep in Settings; the step goal comes from the plan.
- Averages only over days filled in. Calorie numbers can be hidden.

### R17 Encouragement: Done (asked 29 December 2026)
- On Today, under Now: kind words when today or this week is close to its good days or done, when the quarter's good days are reached, and one quote a day.
- Any real move towards the goal weight is a win; reaching it before the goal date is a bigger one. Nothing is said about falling behind or weight going the other way.
- Wording is in `strings.xml`. Without a weekly target, 5 good days is the week's goal.
- Own goals for this week and this month, in Goals. They are not carried forward. Ticking them all earns a kind word.

### R18 Full day record: Done (asked 29 December 2026)
The user wants to paste or type everything about a day: the whole workout, all food, any snack, anything else.
- A "Day notes" card on Today: free text with line breaks, up to 20,000 characters, for the workout, food and snacks.
- A "What happened today" note under each task. Both show in the Day view of Progress.
- "Copy my day" and "Share" give the whole day as text: tasks, meals, notes, numbers and file names.
- Not covered: snacks and sets as separate entries, calories of extra food, searching notes.

### R19 Attach a PDF or document: Done (asked 29 December 2026)
- Attach a file to a task or a day, open it, remove it.
- The app keeps a link to the file, not a copy. The backup holds the link only, so a moved or deleted file, or a new phone, needs attaching again.

### R20 Alarm-style reminder and sounds: Done (asked 29 December 2026)
- "Ring like an alarm" under a task. It rings at the start time, every day that has the task, until answered or for 5 minutes. Off when reminders are off.
- It uses the alarm volume. It is a notification, not a full-screen alarm.
- Settings has a sound picker for reminders and for alarms, listing sounds already on the phone, and a test alarm button. The choice is not in backups.

### R21 Greetings: Done (asked 29 December 2026)
- "Good morning", "Good afternoon" or "Good evening" on Today, with the kind words and quote of R17. No name.

### R22 Quarter view in Progress: Done (asked 29 December 2026)
- Calendar quarter: three month calendars, totals against the quarter before, good-day and strength targets, weight chart.

The AI integration the user asked for is R13.

## Look and access
Colours, touch size, font size, TalkBack and animation limits are in [app/AGENTS.md](app/AGENTS.md). The kolam loop for each good day is the app's signature. The icon is a turmeric B on brick red.

## Safety
Not medical advice. The fixed doctor message must stay visible in Settings, and in any future coach.

## Proposed, not yet specified
Ideas from the user on 29 December 2026. Nothing here is built or agreed in detail. Ask the open questions before designing.

| Idea | Already there | New | Open questions |
| --- | --- | --- | --- |
| P1 Adaptive daily planner | Fixed yearly plan, edits, busy day, time off, Gym or Home | Weekly context, location, work arrangement, a schedule made for each day | Which working days and hours? Which places? May it move plan tasks, or only suggest? |
| P2 Reliable reminders | Before and end reminders, Done, Snooze, restart recovery | Preparation, start and progress reminders, reschedule from the notification | Which tasks, and how many notifications a day are welcome? |
| P3 Execution tracking | Done, did it differently, note per day | Start and end time, duration, partial, skipped, note per task, evidence | What counts as evidence? Do partial tasks count towards a good day? |
| P4 Health, work, food, finance modules | Meals in the plan; R5 and R12 cover health and money | A work module; manual entry wherever a link fails | What should the work module track? |
| P5 Watch notifications | Normal Android notifications | Check that the watch mirrors them | Which watch? |

Also asked: keep the release app small, and check battery behaviour on the phone.

## Out of scope for now
Home-screen widget, phone calendar, meal portions for a second person, watch app, cloud sync, Google Play.
