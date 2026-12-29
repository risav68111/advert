# LMS project guide

**Start here.** This is a Learning Management System (LMS) built to learn Spring Boot and Go.
A person can follow it step by step, and an LLM can use it as project context.

| File | Read it to |
|---|---|
| `README.md` | Know the goal, decisions, setup and rules for LLM helpers |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Know how the parts, tables, login and permissions work |
| [ROADMAP.md](ROADMAP.md) | Know what to build first and what comes next |

If these files conflict with `project_overview/`, **these files win**. The older notes cover only the
auth service and describe a different permission rule. If the code conflicts with these files, point it out
and ask; don't silently pick one.

## Goal

One LMS that works for a course marketplace, a school or a company. The course decides how people join:
open, paid, invited or assigned with a due date. It is one installation with one shared set of users.
Separate isolated organisations (multi-tenancy) are not planned.

## Decisions

| Topic | Decision | Status |
|---|---|---|
| Main app | Spring Boot 4.2, Java 25, Gradle (Groovy) | Decided |
| Database | PostgreSQL; Flyway owns the schema from Phase 2 | Database decided, Flyway recommended |
| Web UI | Thymeleaf + HTMX, JavaScript only for complex screens | Decided |
| Styling | Tailwind CSS + daisyUI, Alpine.js for small interactions | Recommended |
| Phone and computer | Installable website (PWA) first, native apps later | Working choice |
| Web login | Session cookie with CSRF protection | Working choice |
| Native app login | JWT + refresh token on `/api/v1`, added in Phase 10 | Working choice |
| Roles | A user must have at least one role and can have many | Decided |
| Permissions | Stored per user; a role supplies the starting defaults | Decided |
| Build order | Complete the Spring Boot project first, then start Go | Decided |
| Go | Background worker first, then live notifications and chat | Decided |
| Where it runs | Local computer only | Decided |

"Working choice" means it was proposed and not objected to. It can still be changed cheaply before its phase starts.

## Current state (29 December 2026)

Done: the project compiles, its one test passes, and the home page works. There is one `User` entity with
many-to-many roles and permissions.

Not built yet: `role_permissions`, login, permission checks, Flyway, course pages and all Go code.
The next step is [Phase 1](ROADMAP.md#phase-1--ui-foundation).

## Versions

| Tool | Version | Note |
|---|---|---|
| Spring Boot | 4.2.1 | In `build.gradle` |
| Java | 25 | Gradle finds the JDK; the system default may still be 21 |
| Gradle | 9.9.4 | Use `./gradlew`, not the system `gradle` |
| htmx | 2.0.11 | Loaded in `defaultLayout.html` |
| Tailwind / daisyUI / Alpine.js | 4.3.5 / 5.8.3 / 3.17.6 | Not installed yet |
| Go | 1.27.5 | Put `go 1.27.5` in `go.mod`; an older installed Go downloads it automatically |

These were the latest stable versions on 29 December 2026. Check again before starting a phase that adds a tool.

## Run it

```bash
./gradlew bootRun     # http://localhost:8081
./gradlew test        # needs PostgreSQL running
```

Database settings are in `src/main/resources/application.properties`. You can override them with
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`.

If you run the jar directly, use Java 25. Java 21 fails with `UnsupportedClassVersionError`.

## Rules for an LLM helping on this project

The owner is **learning by building**: new to Go, with some Spring experience.

1. Read all three files and the relevant code first. Ask which phase the owner is on.
2. **Guide; don't hand over the finished feature.** Explain the idea, give the next small task, then a hint.
   Show a full solution only when asked, or after a real attempt.
3. In Go, explain new syntax and compare it with Java where that helps.
4. Review the owner's code: say what is right, what breaks, and why.
5. Finish the Spring Boot phases (1-11) before suggesting any Go work. Work on one phase at a time. Don't add libraries, services or abstractions a phase doesn't need.
6. Keep plain join tables as `@ManyToMany`. Don't create a `UserRole` entity unless the link needs its own data.
7. Keep associations lazy. Fix loading problems with a query or a transaction, not `EAGER`.
8. Never edit a Flyway migration that has already run. Add a new one.
9. Check APIs against the versions above. Many online Spring Security examples are outdated.
10. A phase is finished only when its "Done when" checks pass. Then update "Current state" here.
