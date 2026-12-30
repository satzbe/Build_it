# Implementation plan

The order of work. Take the first open item, finish it, update the documents, then stop. Requirement numbers point to [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md). Step texts are in [android-studio-prompts.md](android-studio-prompts.md).

This follows the user's order of 29 December 2026, except that the phone check comes first because the plan starts on 4 January 2027. Done already: backup and restore on the emulator, baseline, audit and coding standards.

## 1. Check on the Xiaomi (before 4 January)
- **Goal:** the app is safe for daily use.
- **Do:** the checklist in [TESTING.md](TESTING.md). The user holds the phone, so guide them click by click.
- **Done when:** the test reminder arrives with the phone locked, also after a restart, and one backup is saved and restored.
- **Needs:** the user and the phone.

## 2. Close the known gaps (done 29 December 2026)

## 3. Get lint working (done 29 December 2026, Android plugin 8.9.3)

## 4. Adaptive daily planner (P1)
- **Blocked** until the user answers the P1 questions in [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md).
- Keep the yearly plan unchanged and add context as a separate layer. Read "Limits and risks" in [ARCHITECTURE.md](ARCHITECTURE.md) first.

## 5. Reminder engine (P2)
- Extend `domain/ReminderPlanner.kt` and `reminders/`. Needs item 4.

## 6. Execution tracking (P3)
- New columns or tables, with a migration and a backup test. Needs item 4.

## 7. Finish Progress, Goals, Planning and Reviews (done 29 December 2026)

## 8. Work module (P4). Health (R5) and money are done
- With manual entry as a fallback. Ask the P4 question first.

## 9. AI coach (R13): blocked
- Needs the user's Firebase project and billing, and stable tracking first.

## 10. Release check (R14, P5)
- Step 11, the Xiaomi again, watch notifications, backup and restore, battery, and release app size.
