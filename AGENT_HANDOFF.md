# Handoff for the next AI agent

For any agent: Claude, OpenAI, Gemini in Android Studio, or another. You need no chat history. These files and the code are the truth. If they disagree, trust the code and fix the document.

## Real state, 29 December 2026, evening
Version 1.6 is built. Status and next action: [PROGRESS.md](PROGRESS.md).

## Two copies, one source
| Folder | Plan inside | Goes to |
| --- | --- | --- |
| this folder | the private plan in `app/src/main/assets` | the user's own phone only. **Never push it.** Its push address is disabled on purpose |
| `../Buildit-public` | a generic sample plan in the same place | GitHub, branch `master` only |

Both have an empty plan in `app/src/clean/assets`, used by the `clean` build (`assembleClean`) for people who make their own plan. The public release file is the clean build. Copy source changes from here to the public folder (never `app/src/main/assets`), check for personal details, and publish only when the user asks.

A backup of this folder from before the cleanup is `../Buildit-backup-2026-12-29.zip`.

## Read in this order
1. [app/AGENTS.md](app/AGENTS.md): the rules. They win over every other file.
2. [AGENTS.md](AGENTS.md): coding standards and which file holds what.
3. [PROGRESS.md](PROGRESS.md): status and the next action.
4. [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md): only the item you will do.
5. [ARCHITECTURE.md](ARCHITECTURE.md): before you change code.
6. [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md) and [TESTING.md](TESTING.md): when your item needs them.

## The user
Not a developer. Write plain English and say exactly what to click. Never say something works unless you built or tested it.

## Rules that are easy to break
- **Git only when the user asks.** Publish to `https://github.com/satzbe/Build_it`, branch `master`.
- Read only the first 3 lines of `app/src/main/assets/plan_days.json`. It is about 620 KB.
- Never invent or rewrite plan content.
- Never put names, weights, money, notes or keys into code, logs or these documents.
- Never delete or weaken a test. Every database change needs a migration and a test.
- Do one item, then stop. No placeholder buttons and no TODOs.

## Before you start
Another agent may be working in the same folder; this has happened. Look at the change times of the files you will edit, and read them again just before you write. Do not undo work you did not make. If a file is changing while you work, stop and ask the user.

Do not count on the Git history to go back to. Before a large change, copy `app/src`, `app/schemas` and the build files to a folder outside the project, and tell the user where it is.

## Commands
Build, unit tests and emulator tests are in [TESTING.md](TESTING.md). The user's phone file is `releases/BuildIt-1.6.apk`, a copy of `app/build/outputs/apk/debug/app-debug.apk`.

## Known traps
| Trap | What to do |
| --- | --- |
| `connectedDebugAndroidTest`, or running tests from Android Studio | Can uninstall the app and delete its data. Emulator only. Use the `am instrument` command |
| Uninstalling to fix an install problem | Deletes the user's data. Never do it on the phone without a saved backup |
| A build from another computer | Has a different signing key, so the phone refuses it as an update |
| Android plugin 8.9.3 with Gradle 9.6 | Builds, lint and release work. Health Connect needs 8.9.1 or higher |
| Red underlines in Android Studio after a build file change | Ask the user to click **File > Sync Project with Gradle Files** |
| Emulator screen asleep | Tests fail with "No compose hierarchies". Send `KEYCODE_WAKEUP` first |
| Emulator running for many hours | Windows can stay invisible and taps go to the screen behind. Restart it before you blame the app |
| `uiautomator dump` | It also shows windows that are not visible. Confirm with a screenshot |
| First tap after a start | The app needs a few seconds. Wait for the screen |
| No alarms set | Correct if the first plan day is more than 48 hours away |
| Reminder does not show on a fresh install | Notifications are off until the user allows them |
| Source files | Some have Windows line endings and some do not. Multi-line search and replace can miss |
| Python | Not installed on this computer |

## Your first task
The "Next action" in [PROGRESS.md](PROGRESS.md).

## When you finish
1. Build and run the unit tests. Run the emulator tests if you changed a screen.
2. Open every screen you changed, and look for crashes in Logcat.
3. Update the documents:
   - [PROGRESS.md](PROGRESS.md): always. Status, recent changes, next action.
   - [TESTING.md](TESTING.md): what you ran, with the date and result.
   - [PRODUCT_REQUIREMENTS.md](PRODUCT_REQUIREMENTS.md): move a requirement to Done, or shorten its Missing list.
   - [ARCHITECTURE.md](ARCHITECTURE.md): if tables, folders, permissions or versions changed.
   - [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md): remove the finished item.
   - [CHANGELOG.md](CHANGELOG.md): one line for what changed.
4. Tell the user what works now, what you tested, what you could not test, and what to check by hand.

## Prompt to paste into any agent
```text
You are taking over the Android app "Build it" in this folder. You have no chat history.
Read AGENT_HANDOFF.md first and follow its reading order. The rules in app/AGENTS.md win.
Then tell me in plain English: where the app stands, and which one item you will do next.
Wait for my OK before you change anything.
I am not a developer. Tell me exactly what to click. Use Git only if I ask.
Never say something works unless you built or tested it.
When you finish, update PROGRESS.md and TESTING.md.
```
