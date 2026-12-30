# Progress

The only place for live status. Last update: 29 December 2026, version 1.6.

Requirements (R numbers): [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md). Test results: [TESTING.md](TESTING.md).

## Completed (code exists and automatic tests pass)
- R1 to R5: plan data, Today, reminders, backup, Health Connect
- R6 to R9: progress, goals, planning, reviews
- R10 to R12: yearly plans, time off, money
- R15 and R16: customisation, water, steps and sleep by hand
- A second build with an empty plan
- R18 to R22: day notes, attached files, alarm and sound choice, greeting, quarter view

Not all of these were checked by hand. See [TESTING.md](TESTING.md).

## Not built
- R14 final bug hunt, and proposed ideas P1 to P5.

## Blocked
- R13 AI coach: the user must first create a Firebase project and turn on billing.
- A signed release build: no signing key is set up. The app files handed out are debug-signed builds.
- Phone checks: the user tries version 1.6 on two phones.

## Known problems
1. On 28 December the "Change task" window was invisible on the emulator. It worked after a restart. Cause not proven.
2. The new screens were not all checked with very large text, and none with TalkBack.
3. The private plan starts on 3 January 2027, so before that Today shows a countdown.

Design limits found by the audit are in [ARCHITECTURE.md](ARCHITECTURE.md).

## Recent changes
See [CHANGELOG.md](CHANGELOG.md).

## Next action
Try version 1.6 on the phones, including the step comparison for R5. Version 1.6 was published on GitHub on 29 December. Then R14, or R13 once Firebase is set up.
