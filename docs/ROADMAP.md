# Roadmap

Work from top to bottom. Each phase leaves you with something that runs. For every phase:
**learn the ideas, do the tasks, pass the checks, answer the questions, commit.**

| Phase | Result | Stack |
|---|---|---|
| 0 ✓ | Project cleaned and compiling | Spring |
| 1 | UI foundation | Tailwind, HTMX |
| 2 | Database migrations, users, roles | Spring, SQL |
| 3 | Signup and login | Spring Security |
| 4 | Role and permission admin | Spring Security |
| 5 | Teachers create courses | Spring, HTMX |
| 6 | Catalog and enrollment | Spring |
| 7 | Learning and progress | Spring |
| 8 | Quizzes | Spring |
| 9 | Installable PWA | JavaScript |
| 10 | JSON API and JWT | Spring |
| 11 | Payments and company reports | Spring |
| | **Spring Boot project complete. Go starts here.** | |
| 12 | Background worker | **Go** |
| 13 | Live notifications | **Go** |
| 14 | Course chat | **Go** |

The first usable LMS is complete after Phase 8, and the Spring Boot project after Phase 11.
**Don't start Go before Phase 11 is finished.** Until then the LMS must work fully without any Go program.

---

## Phase 0 — Clean project ✓

Finished on 29 December 2026: updated versions, removed Maven, moved to one `User` entity, and fixed the join
tables, `ModulesService` and `CourseCategoryRepository`.

## Phase 1 — UI foundation

**Learn:** Thymeleaf layouts and fragments, how HTMX swaps HTML, Tailwind build.

**Tasks**
1. Install `tailwindcss`, `@tailwindcss/cli` and `daisyui` with npm. Replace the CDN script in `defaultLayout.html` with a built CSS file.
2. Create three layouts: public, learner, and staff (teachers and admins).
3. Make reusable fragments: form field with error, alert, table, empty state, pagination.
4. Add Alpine.js and make the phone menu work.
5. Serve htmx and Alpine from your own `static/` folder; the PWA will need this.
6. Decide whether to keep `static/hello.html`. It has Thymeleaf tags that don't run in the `static` folder.

**Hint:** Tailwind only creates classes it finds. Use `@source` to point it at your `templates` folder, and never build class names from pieces.

**Done when**
- [ ] All three layouts work at phone and desktop width.
- [ ] No page loads the Tailwind CDN.
- [ ] One HTMX button updates part of a page.

**Check yourself:** What does an HTMX endpoint return, and how is that different from a JSON API?

## Phase 2 — Database, users and roles

**Learn:** migrations, foreign keys, join tables, transactions, lazy loading.

**Tasks**
1. Create a **new** database, such as `lms_dev`. Your old `lms` database can still have the wrong one-role-per-user rule, because Hibernate's `update` mode doesn't remove old constraints.
2. Add `spring-boot-starter-flyway` and `org.flywaydb:flyway-database-postgresql`.
3. Write `V1__users_roles_permissions.sql` in `src/main/resources/db/migration`, then a migration for the existing course and quiz tables.
4. Set `spring.jpa.hibernate.ddl-auto=validate` and `spring.jpa.open-in-view=false`.
5. Add `role_permissions` to the `Roles` entity as a simple `@ManyToMany`.
6. Add the starting roles, permissions and defaults from [ARCHITECTURE.md](ARCHITECTURE.md#starting-permissions) in a migration.
7. Add getters and setters or behaviour methods to the entities, and create the user repositories. Avoid Lombok `@Data` on entities.
8. Write `UserService.createUser(...)`: require a role, hash the password, save, and copy the default permissions in one transaction.

**Hint:** Entity field `createdAt` becomes column `created_at`. Let the `validate` error tell you which column is missing.

**Done when**
- [ ] An empty database is built just by starting the app.
- [ ] Creating a user without a role fails.
- [ ] A user with two roles gets both sets of permissions, without duplicates.
- [ ] Editing a role's defaults doesn't change an existing user.
- [ ] If copying permissions fails, no user is saved.

**Check yourself:** Why shouldn't you edit a migration that has already run?

## Phase 3 — Signup and login

**Learn:** security filter chain, authentication versus authorization, sessions, CSRF, BCrypt.

**Tasks**
1. Add `spring-boot-starter-security`, and `spring-boot-starter-security-test` for tests.
2. Create `CustomUserDetails` and `CustomUserDetailsService`. Load permissions from `user_permissions` only.
3. Create `SecurityConfig` with a `SecurityFilterChain` and a BCrypt `PasswordEncoder`.
4. Build signup, login and logout pages. Signup always gives `STUDENT`.
5. Send the CSRF token with HTMX requests by setting the header in the `htmx:configRequest` event.
6. Create the first admin from environment variables, only if no admin exists.
7. Move the database password from `application.properties` to an environment variable.

**Hint:** With one `UserDetailsService` bean and one `PasswordEncoder` bean, Spring Security connects them for you. Don't build an `AuthenticationManager` by hand unless you need one.

**Done when**
- [ ] Correct login works; a wrong password and an unknown email show the same message.
- [ ] A suspended user can't log in.
- [ ] An HTMX POST without the CSRF token gets 403.
- [ ] Sending `role=ADMIN` in the signup request still creates a student.

**Check yourself:** Why does a session cookie need CSRF protection when a bearer token header doesn't?

## Phase 4 — Role and permission admin

**Learn:** method security, ownership, stale sessions, audit thinking.

**Tasks**
1. Turn on method security and protect services with `hasAuthority(...)`.
2. Build a user list with search and pagination.
3. Build a page to add or remove a user's roles, and to edit that user's own permissions.
4. Build a page to edit a role's default permissions, with a note that existing users don't change.
5. When removing a role, show which permissions will go and let the admin adjust them.
6. Block self-promotion and removal of the last permission manager.
7. End a user's sessions after their access changes.

**Hint:** For ending sessions, look at `SessionRegistryImpl`, `maximumSessions(-1)` and `HttpSessionEventPublisher`. Your `CustomUserDetails` needs `equals` and `hashCode` based on the user ID.

**Done when**
- [ ] Two users with the same role can have different permissions.
- [ ] Removing a role keeps permissions that another role also gives.
- [ ] A user whose permission was removed can't use it on the next request, even if already logged in.
- [ ] Opening a protected URL directly gives 403; hiding the button is not enough.

**Check yourself:** Why check `course:create` in code instead of the `TEACHER` role?

## Phase 5 — Teachers create courses

**Learn:** form validation, DTOs, ordering, file upload.

**Tasks**
1. Admin manages categories.
2. Teacher creates and edits a draft course, then adds modules and lessons.
3. Support text lessons and embedded video links first. Add file uploads after that.
4. Reorder modules and lessons with up/down buttons, then try drag and drop as your first JavaScript island.
5. Publish only when the course has a title, a category and at least one lesson.

**Hint:** Don't bind forms straight to entities. A small form class stops users from setting fields such as `status` or `instructor`.

**Done when**
- [ ] A teacher can't edit another teacher's course by changing the ID in the URL.
- [ ] Invalid forms keep the typed values and show errors.
- [ ] Order stays correct after a reload.
- [ ] Unsafe uploads and oversized files are rejected.

**Check yourself:** What is a DTO, and what goes wrong without one here?

## Phase 6 — Catalog and enrollment

**Learn:** search queries, N+1 queries, unique constraints, simultaneous requests.

**Tasks**
1. Public catalog with search, category and level filters, and pagination.
2. Course page with its outline.
3. Enrollment for `OPEN`, `INVITE` and `ASSIGNED`. Show `PAID` as unavailable until Phase 11.
4. "My courses" page showing due dates.

**Done when**
- [ ] Draft courses never appear publicly.
- [ ] Clicking Enroll twice quickly creates one enrollment.
- [ ] A catalog page uses a small, fixed number of SQL queries.
- [ ] People who aren't enrolled can't open lessons or their files.

**Check yourself:** Why is a unique constraint safer than checking first in Java?

## Phase 7 — Learning and progress

**Learn:** calculated versus stored data, making repeated requests safe.

**Tasks**
1. Lesson page with outline, previous and next.
2. Mark a lesson complete with HTMX and update the progress bar.
3. Complete the course when all lessons are complete.
4. Teacher view of student progress.

**Done when**
- [ ] Marking the same lesson twice has no extra effect.
- [ ] Progress is correct after a lesson is added to the course.
- [ ] `completed_at` is set once. Decide and write down what happens if lessons are added after that.

## Phase 8 — Quizzes

**Learn:** changing a schema that has data, server-side grading, unit tests.

**Tasks**
1. Write a migration that moves quiz options into `question_options`.
2. Build a question editor for teachers.
3. Let students start, submit and review attempts.
4. Grade multiple choice, true/false and one-word answers automatically. Teachers grade short answers.
5. Passing the quiz completes its lesson.

**Hint:** Put grading in a plain Java class with no Spring or database code. It becomes easy to test.

**Done when**
- [ ] The page source and network tab never show correct answers before submission.
- [ ] Submitting twice doesn't create two scores.
- [ ] Grading tests cover blank, wrong, right and partial attempts.

**You now have a usable LMS.**

---

## Phase 9 — Installable PWA

**Learn:** web app manifest, service worker, caching.

**Tasks**
1. Add a manifest with names, colours and icons.
2. Add a service worker that caches CSS, JavaScript and icons, and shows an offline page.
3. Test installation on your computer. A phone needs HTTPS to install it, because only `localhost` is exempt.

**Done when**
- [ ] The app installs and opens in its own window.
- [ ] Offline shows your offline page.
- [ ] After logout, no private page can be opened from the cache.
- [ ] A new version replaces the old cached files.

## Phase 10 — JSON API and JWT

**Learn:** REST design, JWT, refresh token rotation, API documentation.

**Tasks**
1. Move the existing `/api` and `/api/v1/user/` endpoints under one clear design.
2. Add `/api/v1` endpoints for catalog, enrollment, lessons and progress using the existing services.
3. Add a second filter chain for the API, ordered before the web chain, with JWT support.
4. Add login, refresh and logout endpoints for native apps.
5. Return errors in one consistent format and create OpenAPI documentation.

**Done when**
- [ ] The website still uses sessions, and the API rejects session cookies.
- [ ] Reusing an old refresh token cancels that login.
- [ ] The same permission tests pass through both the web and API.

**Check yourself:** Why keep access tokens short-lived?

## Phase 11 — Payments and company reports

**Tasks**
1. Add orders with a **fake local payment provider**. Enroll the student only when the server confirms payment.
2. Make payment confirmation safe to receive twice.
3. Add reports for completion, overdue courses and quiz results, with CSV export.

**Done when**
- [ ] Changing the price in the browser doesn't change the amount charged.
- [ ] The same payment confirmation twice creates one enrollment.
- [ ] Reports match a small set of data you counted by hand.

**The Spring Boot project is now complete.** Commit and tag it before starting Go.

---

## Phase 12 — Go: background worker

**Go warm-up** (small throwaway programs)
1. `go mod init`, packages, functions, structs, slices and maps.
2. Errors as return values, `defer`, pointers.
3. Interfaces and table-driven tests.
4. Goroutines, channels, `select` and `context`.

| Java | Go |
|---|---|
| Class | Struct with methods |
| `implements` | Automatic when the methods match |
| Exceptions | Returned `error` values |
| `try/finally` | `defer` |
| Thread pool | Goroutines and channels |
| Gradle | `go` command and `go.mod` |

**Tasks**
1. Add the `jobs` table through Flyway and a Spring `JobService` that adds jobs in the current transaction.
2. In `go/cmd/worker`, connect with `pgx` and print one pending job.
3. Claim jobs with the SQL in [ARCHITECTURE.md](ARCHITECTURE.md#5-spring-to-go-the-jobs-table).
4. Add a handler per job type, then retries, timeouts and recovery of stuck jobs.
5. Run several jobs at once with a fixed number of goroutines.
6. On Ctrl+C, stop taking jobs, finish current ones, then exit.
7. Send welcome emails to a local test mailbox such as Mailpit, so no real email leaves your computer.
8. Generate certificates, due-date reminders and large report exports.

**Hint:** Write it with one worker and no goroutines first. Add concurrency only after that works. Libraries such as River do all this, but writing it once is the lesson.

**Done when**
- [ ] Two running workers never claim the same job at the same time.
- [ ] A rolled-back signup leaves no job.
- [ ] A failing job retries later and finally becomes `failed`.
- [ ] Killing the worker mid-job doesn't lose the job.
- [ ] `go test -race ./...` passes.

**Check yourself:** What does `SKIP LOCKED` do? Why can a job still run twice?

## Phase 13 — Go: live notifications

**Learn:** `net/http`, Server-Sent Events (SSE), JWT checking, PostgreSQL `LISTEN/NOTIFY`.

**Tasks**
1. Spring saves notifications and shows them on a normal page first.
2. Spring creates connection tickets as described in [ARCHITECTURE.md](ARCHITECTURE.md#go-realtime-connection-ticket).
3. Build `go/cmd/realtime` with a health check, then an SSE endpoint that checks the ticket.
4. Send `NOTIFY` with the notification ID when one is saved. Go loads it and sends it to that user's connections.
5. Write a small JavaScript file that gets a ticket, connects, and gets a **new** ticket for every reconnect.

**Hint:** The browser's automatic SSE reconnect reuses the old ticket, which has expired. Close the connection on error and reconnect yourself, waiting longer each time.

**Done when**
- [ ] A notification appears in two open tabs without a reload.
- [ ] Another user never receives it.
- [ ] Expired, reused or changed tickets are rejected.
- [ ] After Go restarts, tabs reconnect and missed notifications appear.
- [ ] Closing tabs doesn't leave goroutines running.

**Check yourself:** `NOTIFY` messages are lost if nobody is listening. Why is that acceptable here?

## Phase 14 — Go: course chat

**Learn:** WebSockets, shared state, slow clients, broadcast.

**Tasks**
1. Add `chat_messages` and show recent history from Spring.
2. Add a WebSocket endpoint in Go, for example with `github.com/coder/websocket`.
3. Create a hub that tracks which connections are in each course room.
4. Save each message, then broadcast it.
5. Add size and rate limits, and message deletion for moderators.

**Hint:** Let one goroutine own the room map and talk to it through channels. Give each client a small send queue, and disconnect a client whose queue is full.

**Done when**
- [ ] Only enrolled users and course staff can join a room.
- [ ] A message containing `<script>` appears as text.
- [ ] One slow browser doesn't delay the others.
- [ ] Connections from another website's origin are refused.
- [ ] `go test -race ./...` passes.

**Check yourself:** When is SSE enough, and when do you need WebSockets?

---

## Later ideas

Email verification and password reset, Google login, passkeys, native apps, video conversion in Go, and putting it online.
Before going online, email verification, password reset, HTTPS and database backups are no longer optional.
