# Rules for every agent and developer

Read in this order before any work:
1. `app/AGENTS.md`: product and Android rules. If anything here disagrees with it, it wins.
2. This file: coding standards.
3. `AGENT_HANDOFF.md`: how to take over, commands and known traps.
4. `PROGRESS.md`: status and the next action.

Use Git only when the user asks. The published repository is `https://github.com/satzbe/Build_it`, branch `master`. Never create a repository under `SathishKumarRNLT`. Never commit a personal setup file or backup. Do not open all of `app/src/main/assets/plan_days.json`; read only its first 3 lines.

## Engineering principles
1. Keep it simple. Readable code beats clever abstraction.
2. Follow the existing architecture before adding a new one. See `ARCHITECTURE.md`.
3. One responsibility for each class, function and component.
4. No duplicated business logic. Rules and calculations live in `domain/`.
5. No library, framework or dependency without a real need.
6. No giant files, functions or classes. Split a file when you add to one that is already large.
7. No features or abstractions for "maybe later".
8. Do not hardcode personal schedules where a setting fits. Never rewrite the imported plan.
9. No silent failures. Do not swallow an exception without telling the user or handling it.
10. No destructive database migrations.
11. Every meaningful feature has tests.
12. Update the documents in the same job as the code.
13. Stay offline-first and easy on the battery.
14. Keep working behaviour working.
15. Never say something is tested when it is not.

## Naming
| Element | Convention | Example |
| --- | --- | --- |
| Classes, composables | PascalCase | `TodayViewModel`, `TodayScreen` |
| Functions, variables | camelCase | `calculateNextTask`, `workStartTime` |
| Constants | UPPER_SNAKE_CASE | `MIN_KCAL` |
| ViewModels, repositories | name + `ViewModel` / `Repository` | `PlanRepository` |
| Use cases, only if one is needed | Verb + `UseCase` | `CompleteTaskUseCase` |
| Database entities | singular, ending `Entity` | `TaskTickEntity` |
| Tests | subject + behaviour | `DomainRulesTest` |
| Resources | snake_case | `ic_notification` |

## Code
- Use the existing package names and patterns. Do not move files only to match a diagram.
- Prefer immutable data classes, clear names and named constants over magic numbers.
- All screen text goes in `strings.xml`.
- UI holds no business rules. No database access in composables.
- Keep Android APIs out of `domain/`.
- Add an interface only when there is a second implementation, or a test needs a fake.
- Coroutines and Flow, used as the existing code uses them.
- Follow the existing formatting. Check with `:app:lintDebug`.

## Who owns what
| Document | Holds |
| --- | --- |
| `AGENT_HANDOFF.md` | How to start and finish a job |
| `PRODUCT_REQUIREMENTS.md` | What the app must do, and proposed ideas |
| `PROGRESS.md` | Real status, checked against the code. A screen existing does not make a feature done |
| `IMPLEMENTATION_PLAN.md` | Order of work |
| `ARCHITECTURE.md` | How it is built, and its limits |
| `TESTING.md` | What ran, and the phone checklist |
| `CHANGELOG.md` | What changed, by date |
| `README.md` | Overview and setup |

Put each fact in one place and link to it.
