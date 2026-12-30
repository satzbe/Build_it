# Prompts for the Android Studio agent

Paste one step at a time. Move on only when the check passes. Steps 1 to 4 already give you a daily app, so aim to finish those before 4 January. Keep using your web tracker until the app has run for a week without a problem.

## Before step 1 (15 minutes)

1. Update Android Studio to the latest stable version.
2. **New Project > Empty Activity**. Name `Build it`, package `com.example.buildit`, minimum SDK **API 34**, Kotlin DSL.
3. Copy `AGENTS.md` into the project's top folder, next to `settings.gradle.kts`.
4. Create `app/src/main/assets` and copy `plan_library.json` and `plan_days.json` into it.
5. Connect your phone with USB debugging on. It needs Android 14 or later.
6. Turn on Git: **VCS > Enable Version Control Integration**. Commit now, and again after every step that passes. If a step goes wrong, you can go back.
7. Open **Agent**. Use **Planning** mode for each step, read its plan, then let it build.

The files hold your tasks, meals, workouts and study plan. They leave out your name, weight, salary, loans and family health. Enter weight and money inside the app.

---

## Step 1. Plan data and rules

```text
Read AGENTS.md and follow it for all work in this project.

Goal of this step: the data layer and the rules, with tests. No screens yet, except a plain text screen that shows today's date and the number of tasks loaded.

1. Read plan_library.json and only the first 3 lines of plan_days.json. Tell me the data model you will use before you write code.
2. Create the Room database: imported plan days and tasks, user plan edits, day log (busy-day flag, weight, waist, note, unplanned spending), task ticks (done or did it differently, source manual or health_connect), problem count corrections, goals, and app metadata. Add other tables in later steps with migrations.
3. Import both files once, in a single transaction, safely if the app is killed halfway.
4. In domain/, write the rules in AGENTS.md: good day, busy day, run, study minutes, problem totals, targets for a week and a quarter.
5. Unit tests must include these facts from the plan files:
   - 363 days and 3,210 tasks are imported. Importing twice changes nothing.
   - 2027-01-04 has 9 tasks, starts at 08:00, training is "Home strength".
   - 2027-01-09 has 8 tasks.
   - 2027-01-11 starts at 07:00 with Gym A, 2027-01-13 is Gym B, 2027-01-15 is Gym A.
   - From 4 January to 30 June, all tasks ticked gives 98 dsa and 50 sql problems.
   - 5 ticks is not a good day, 6 is. 3 of 3 on a busy day is.
   - good, miss, good gives a run of 2. good, miss, miss, good gives a run of 1.
   - An unfinished today never breaks yesterday's run.
   - Warm-up day 2027-01-03 needs 2 ticks and never counts in totals.

Build, run the tests and show me the results.
```

**Check:** all tests pass, and the phone shows a task count.

---

## Step 2. Today screen

```text
Build the Today screen and the app frame. This is the screen I use every day, so it matters most.

- Bottom bar with 4 tabs: Today, Plan, Progress, Goals. Settings is an icon at the top. Show only tabs that work; the others arrive in later steps.
- Top: day name, date, day number of the plan, arrows for previous and next day, and a tap to return to today.
- Under it: a week strip, Monday to Sunday, where each good day is a drawn kolam loop.
- A large "Now" card: the current or next unfinished task, its time and length, one big Done button and a smaller "Did it differently".
- Then all tasks for the day in time order. One tap on the circle ticks it. Tapping the row opens its steps, or for a meal its amounts, calories and protein.
- Inside the first task: weight, with - and + of 0.1 kg starting from my last weight. On Sundays also waist in inches. Inside problem tasks: - and + for problems solved. Inside "Close the day": unplanned spending with +50, +100, +500, and a one-line note.
- "Tick due tasks" ticks everything whose time has passed. "Busy day" switches to 3 tasks and back.
- Every tick has Undo for 5 seconds.
- Past days can be edited. Future days can be viewed but not ticked.
- Before 4 January 2027, show the warm-up day if there is one, otherwise a countdown to day 1.

First launch: 2 short screens only. Ask for start weight, goal weight, goal date and calorie level. All can be skipped and changed in Settings.

Animations:
- Tick: the circle fills with a small bounce and a light vibration, about 200 ms.
- The tick that makes a good day: the kolam loop for today draws itself in about 700 ms, once, with the text "That makes it a good day." Undo removes the loop.

Add Compose UI tests for: tick, undo, busy day and back, ticking all, and editing yesterday.
Check on the device: rotate the phone, close and reopen the app, dark theme, 200% font.
```

**Check:** tick six tasks, close the app fully, reopen it. Everything is still there.

---

## Step 3. Reminders

```text
Add reminders for each task.

- Two styles in Settings: "Before and after every task", and "Only the key ones" (first task, training, problem, learn, Sunday prep, close the day). Default: key ones. Also the last reminder of the day from plan_library.json.
- Before: 10 minutes early, "Get ready: Gym A at 07:30". After: at the end time, only if the task is not ticked yet.
- If one task ends within 15 minutes of the next one's start, send one combined reminder instead of two.
- Notification buttons: Done, and Snooze 10 min. Done ticks the task without opening the app, removes the notification, and works if the app is closed. Pressing it twice must not cause an error or a second tick.
- Use AlarmManager with exact alarms and the USE_EXACT_ALARM permission. This app is only for my own phone, not Google Play. Leave a comment that this permission must be reviewed before any Play release.
- Schedule only the next 48 hours. Reschedule on app start, after reboot, app update, time or time zone change, plan edit, busy-day switch, and once a day through WorkManager. Never leave a duplicate or old alarm.
- Ask for notification permission with a short reason, after the first tick and not at launch. If it is refused, the app keeps working and Settings shows how to turn it on.
- My phone is a Xiaomi with HyperOS, which can stop background apps. Add a "Reminders not arriving?" page in Settings with buttons that open this app's battery and app settings, the steps for Autostart and "No restrictions", and a "Send a test reminder in 1 minute" button. If a settings page can't be opened, show the written steps instead of crashing.

Test: the scheduling rules with a fake clock, a reboot, a time zone change, and the Done button with the app closed.
```

**Check:** press the test button, lock the phone and wait. Then restart the phone and test again.

---

## Step 4. Backup

```text
Add backup in Settings.

- "Save backup" writes one JSON file with all my data, a version number and the date, through the system file picker. "Restore" reads it back.
- Restore first checks the whole file, shows what it contains (dates, number of ticks) and asks me to confirm. It replaces data in one transaction. A damaged or newer file shows a clear message and changes nothing.
- Remind me gently on Today if there has been no backup for 14 days.
- Later steps that add tables must add them to the backup, and older backups must still restore.

Test: save, clear the app's data, restore, and compare every table. Test a damaged file and an empty file.
```

**Check:** save a backup, uninstall the app, install again, restore.

---

## Step 5. Health Connect

```text
Connect the app to Health Connect. Read only, never write. My other apps, such as my workout and step apps, already write to it.

Read: steps, distance, exercise sessions, sleep, weight, heart rate, resting heart rate, blood pressure, total calories burned.
Extra permissions: READ_HEALTH_DATA_HISTORY for data older than 30 days, and READ_HEALTH_DATA_IN_BACKGROUND. Check each feature's status first and ask for these two separately, later, each with one sentence on why.

Permissions:
- Declare exactly the read permissions used. Add the privacy screen Health Connect needs: an exported activity-alias with action android.intent.action.VIEW_PERMISSION_USAGE, category android.intent.category.HEALTH_PERMISSIONS and permission android.permission.START_VIEW_PERMISSION_USAGE.
- Each data type works alone. If I allow only steps, steps must work and the rest show "Not connected".
- Check permissions before every read, because I can remove them at any time. If the permission dialog no longer appears, open Health Connect settings instead.

Reading:
- Steps, distance, calories and sleep: use the aggregate API, so two apps do not count twice. Never add raw step records together. Use LocalDateTime ranges for daily groups. Days without data are missing from the result: show "No data", never 0.
- Total sleep belongs to the day I wake up. Aggregate from 18:00 the day before to 18:00.
- Weight: the first reading of the day. A weight I typed in the app always wins.
- Follow all pages when reading records. On a rate limit, wait and retry later, and keep showing the saved values.
- Save daily summaries in Room, with the source and the time of the last sync. Sync on app open, on pull to refresh, and about every 3 hours in the background if allowed. Always reread the last 7 days, because apps can sync late. On first connect, load what is allowed.

Use it:
- Today shows steps against today's step goal, last night's sleep and latest weight.
- An exercise session of 20 minutes or more that fits today's training type ticks the training task by itself and is marked "from Health Connect". Strength needs a strength or gym type; cardio and family walk accept walking, running or cycling. If the type doesn't fit, only suggest it.
- If I remove an automatic tick, it must stay removed.
- Settings has a Health Connect page: status of each data type, last sync, Sync now, Manage permissions.

Test with a fake Health Connect source: no permission, some permissions, permission removed, no data, two apps writing steps, late data, midnight, and a sync that fails halfway.
```

**Check:** compare yesterday's steps with the Health Connect app. In Health Connect, put your most trusted step app at the top of its priority list. In each health app you use, turn on syncing to Health Connect.

---

## Step 6. Progress: day, week, month

```text
Build the Progress tab with a switch: Day, Week, Month, Year. Arrows move back and forward, and a tap on any day opens it.

- Day: ticks, food (calories and protein ticked against planned), steps, sleep, workout, study minutes, problems, weight, spending, note.
- Week: good days, strength sessions, step-goal days, study hours, problems, SQL, average weight, average sleep, each against its weekly target and last week.
- Month: a calendar with good days marked, totals, a weight chart and a steps chart, compared with last month.
- Year: the full kolam. 12 rows, one dot for each day, and good days join as loops. Also total good days, training days, study hours and problems.
- Weight chart: daily points, a 7-day average as the main line, and a dashed line from start weight to goal weight. Judge by the average, never by one day.
- Draw charts with Compose Canvas, no chart library. Every chart has labelled axes with units, shows values on tap, and has a text description for TalkBack.
- Missing data is a gap, never 0. With fewer than 3 points, show a friendly message instead of a chart.
- Weekly and quarterly numbers must come from the same domain functions everywhere.

Test totals for a week that crosses a month end, an empty week, a leap from no data to data, and a full year with every day filled. Scrolling must stay smooth.
```

**Check:** add up one week by hand and compare.

---

## Step 7. Goals and planning

```text
Build the Goals tab and the Plan tab.

Goals:
- Short: this week's targets. Middle: this quarter and the half year. Overall: the year. Each shows progress, days left and one plain line: Done, On pace, or Behind by N.
- Load quarters, must-finish items and targets from plan_library.json. I can tick, edit, add and archive items. Linked goals (good days, problems, strength, steps, weight) update by themselves.
- Each goal has one line for "Why this matters", shown when I am behind.
- Good-day rewards from the library, with text I can change.
- Reaching a goal or reward: a small burst of kolam dots for under 800 ms and one line of text. Once per goal, never again after a restart.

Plan:
- The week at a glance: tasks, study topic, training and meals for each day.
- Sunday prep: checklist and shopping list for my calorie level, with Copy.
- Edit a task: time, length, title, or skip it. Ask "Only this day", "This and future days" or "Every <weekday>". Past days never change. "Restore original plan" undoes my edits.
- My availability: free time blocks for each weekday, and days off or travel with dates. Warn when a task sits outside my free time or overlaps another, and offer the nearest free slot. Suggest only; I decide.
- Interests: a short list of things I enjoy. Use it for reward ideas and for a small treat after a good week.
- Gym or Home switch. Home replaces gym sessions with the Home strength workout from the library.

After any plan edit, reminders and targets update at once. Test each edit choice, restore, travel days and overlaps.
```

**Check:** move Friday's gym by 30 minutes. Today, Plan and the reminder must all show the new time.

---

## Step 8. Reviews

```text
Add reviews, inside Goals.

- Weekly on Sunday, monthly on the last day, quarterly on the quarter's end date, yearly on 31 December. One card on Today when a review is due. It stays available later if I miss it.
- Each review opens with the numbers already filled in: results against targets, best day, most skipped task, average sleep, steps and weight change, and comparison with the last period.
- Then three questions: What went well? What did not? What one thing will I change? Offer tappable answers based on the numbers, plus free text. A weekly review must take under 2 minutes.
- "What I will change" shows on Today during the next period, and the next review asks if it worked.
- The yearly review joins everything: the kolam, first and last weight, totals, goals finished, my own answers through the year, and 3 goals for next year.
- Save drafts as I type. Old reviews can be read in a list.

Everything works without AI. Test an empty week, a missed review, and a draft after the app is closed.
```

**Check:** fill in one weekly review, close the app halfway, and return to it.

---

## Step 9. Money

```text
Add a simple Money screen, opened from a card in Progress. All amounts are in rupees with Indian grouping (₹1,00,000), stored as whole paise in a Long, never as a floating-point number.

- Monthly take-home pay and a list of fixed payments with amount and due day. Tick each when paid. The list repeats each month and can be changed for one month or from now on.
- Quick spending entry with a few categories and optional monthly limits. Unplanned spending from "Close the day" is included once, not twice.
- Loans: name, balance, rate, monthly payment, due or renewal date. Show balance over time and an estimated closing month, marked as an estimate. If the payment does not cover the interest, say so instead of showing a date.
- Savings goal with progress.
- At the top, one number: what is left this month if I follow the plan.
- Optional phone lock (fingerprint or PIN) for this screen.

I will enter all the numbers myself. Do not add example amounts. Test month ends, due day 31 in short months, and zero or missing pay.
```

**Check:** enter one real month and compare the total with your budget sheet.

---

## Step 10. AI coach

Before this step: create a Firebase project, add the Android app, put `google-services.json` in `app/`, and turn on **AI Logic** with the Gemini Developer API. Link a billing account and set a small budget alert. On the free tier, Google may use what you send to improve its products and people may read it, so it is not suitable for health details.

```text
Add an AI coach with Firebase AI Logic (Gemini Developer API backend). The app must work fully without it.

- Open it from a button on Today, Goals and each review. Ready questions: "I missed two days, what now?", "Fix today, I have only 1 hour", "Am I on track?", "Explain this task", "Why did my weight not move?". Free text too.
- The coach gets a short summary built in domain/: today's tasks and ticks, last 14 days, current goals, availability and interests. Health numbers, money and notes are three separate switches, all off at the start. Never send my name. "See what is sent" shows the exact text.
- The coach cannot change anything by itself. It can only propose changes through function calls: move a task, shorten a task, switch to busy day, switch gym or home, set the weekly focus. Each proposal is a card with before and after, and Accept or No thanks. Accept uses the same code as a manual edit and can be undone.
- Check every proposal in code before showing it: valid task and date, not in the past, no overlap, never below 2000 kcal, never more training after a poor night. Drop invalid ones.
- Behaviour: short, kind, practical, plain English. Use only the numbers it was given and say when data is missing. One next step, not a list. Never diagnose, never suggest medicine, fasting or eating less than the plan. For chest pain, fainting or breathlessness, show the fixed doctor message from strings.xml, chosen by the app before any AI call.
- Model name comes from Remote Config with the default "gemini-3.8-flash". Limit reply length and allow 30 questions a day.
- Turn on Firebase App Check: debug provider for the debug build I run on my own phone, Play Integrity for release. No key or debug token in the code or in git.
- No internet, limit reached, timeout, blocked or empty reply: a clear message and Retry. My question is never lost.

Test with a fake model: a normal answer, a valid proposal, invalid proposals, a timeout and no network.
```

**Check:** turn on airplane mode and ask a question. Then ask it to move a task, and undo it.

---

## Step 11. Bug hunt

```text
Add no features. Act as a strict tester and find what is broken.

1. Run all unit and UI tests and lint. Fix every error, and each warning that points to a real problem.
2. On the device, go through every screen and button, in light and dark theme, at 200% font, in both directions of rotation.
3. Try to break it: tap fast and twice, change the date and time zone, cross midnight with the app open, reboot, fill storage, use airplane mode, remove each permission while the app is open, kill the app during import, sync, backup and restore.
4. Check that upgrading from the first database version keeps all data, and that every table is in the backup.
5. Check that no health, money or note text appears in Logcat, and that git holds no key.
6. Check start-up time and that a full year of data scrolls smoothly.

Give me a table: what you tried, result, fix, and the test that now protects it. List honestly what you could not test. Then fix the problems one at a time, building and testing after each.
```

---

## When something breaks

```text
Bug: <what I did, what happened, what should have happened>.
Read Logcat and find the real cause before you change code. Tell me the cause in 2 sentences. Write a test that fails because of this bug, make the smallest fix, then run all tests. Do not change anything else.
```

## Install and update

Always run the app from the same computer with the same build type. A different signing key can force an uninstall, and that deletes your data. Save a backup before every update.

## Left for version 2

Home-screen widget, phone calendar, your wife's meal portions, a watch app, cloud sync, Google Play release.
