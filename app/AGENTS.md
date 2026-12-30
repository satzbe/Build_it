# Build it: rules for the agent

An offline Android app. It turns a ready-made 2027 plan into daily ticks, shows progress, and helps the user stay on plan. It must stay simple: most days are only taps. Fewer taps always wins over more features.

Status, architecture, roadmap, tests and handoff steps are in the project's top folder. Start with `AGENT_HANDOFF.md`. If another file disagrees with these rules, these rules win.

## Stack
- Kotlin, Jetpack Compose, Material 3, one `app` module, package `com.example.buildit`.
- minSdk 34 (Health Connect is part of the system from Android 14), latest stable compileSdk, 36 or higher.
- Room for data, DataStore for settings, WorkManager for background sync, Navigation Compose, kotlinx.serialization.
- Manual dependency injection through one `AppContainer`. No Hilt.
- Health Connect: `androidx.health.connect:connect-client:1.1.0` (stable). Do not use an alpha.
- Stable library versions only, in `gradle/libs.versions.toml`. Check that a version exists before you use it.
- Works fully offline. No login, ads or analytics. Only the AI coach uses the internet.

## Structure
- `data/` Room, Health Connect, repositories. `domain/` plain Kotlin rules with no Android imports. `ui/<screen>/` screen plus ViewModel. `reminders/`, `coach/`.
- ViewModels expose one immutable `StateFlow<UiState>` with loading, content, empty and error states.
- Every calculation (good day, run, totals, targets) lives in `domain/` and has unit tests. The UI never recalculates.

## Plan data
- `app/src/main/assets/plan_library.json`: rules, workouts, meals, quarters, step goals, weekly targets, prep, shopping, dates.
- `app/src/main/assets/plan_days.json`: one day per line, 363 days, about 620 KB. NEVER open the whole file. Read the first 3 lines to learn the shape.
- Import both into Room once, in one transaction. Never invent or rewrite plan content. If something is missing, ask.
- A task with `meal` takes its text and calories from `meals` in the library, at the user's chosen level.
- User edits to the plan are stored separately from the imported plan, so the original can always be restored.

## Rules that must be exact
- A good day is 6 ticked tasks. On a "busy day" (3 tasks) it is all 3. A tick marked "did it differently" counts fully.
- A normal day also becomes a good day if all 3 busy-day tasks were ticked. Switching modes never deletes ticks.
- Run: count of good days going back from today. One missed day does not break it and is not counted. Two missed days in a row end it. Today counts only once it is good, and is never a miss before midnight.
- Days before 2027-01-04 are warm-up: 2 ticks needed, never part of totals or the run.
- Time off neither breaks the run nor counts in it, and has no reminders. A good day during time off still counts.
- Each year is its own plan. Renewing never changes an older year, and the run continues across years.
- `studyMin`, `dsa` and `sql` on a task are added to totals only when it is ticked. The user can correct the problem count by hand.
- Step goals sit beside the ticks and do not count towards the 6.
- Calorie level can be 2300, 2150 or 2000. Nothing in the app, including the coach, may go below 2000.

## Dates and time
- Store a day as an ISO `LocalDate` string and a time as `HH:mm`. Never use a UTC timestamp to decide which day something belongs to.
- Use `java.time` and an injected `Clock`. Weeks start on Monday. If the app is open at midnight, "today" moves by itself.

## Look
- Warm and calm. Brick red `#A02C17`, turmeric `#FFC21F`, rice white, dark brown text `#2A120B`. Support dark theme. Do not use dynamic colour.
- Every good day draws one kolam loop (a South Indian dot-and-line pattern). It is the app's signature.
- Short plain English. No guilt, no red "failed" labels. After a miss, say today is the one that matters.
- Touch targets at least 48 dp. Must work at 200% font size and with TalkBack. All text in `strings.xml`.
- Animations: under 800 ms, never block a tap, and turned off when the system removes animations.

## Privacy and safety
- Health, money and notes stay on the phone. Never log them. `android:allowBackup="false"`.
- No keys or secrets in code.
- Use Git only when the user asks. The published repository is `https://github.com/satzbe/Build_it`, branch `master`. Never create a repository under `SathishKumarRNLT`. Never commit a personal setup file or backup.
- Not medical advice. For chest pain, fainting or breathlessness that does not settle with rest, always show: "Stop and see a doctor the same day."

## How to work
- Do only the step asked for. Do not build later steps early or add extra features.
- After each step: build, run unit tests, install on the connected device, open every changed screen, and check Logcat for crashes. Fix what you find.
- After each step, update `PROGRESS.md` and `TESTING.md`. Never run `connectedDebugAndroidTest` on the user's phone: it can delete the app's data.
- Never delete a test, weaken it or hide an error to make a build pass. Never use `fallbackToDestructiveMigration`. Every schema change needs a migration and a test.
- No placeholder buttons, no TODOs, no fake data in the finished step.
- Finish with: what works now, what you tested, what you could not test, and what I should check by hand.
