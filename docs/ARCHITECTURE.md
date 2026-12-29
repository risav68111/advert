# Architecture

## 1. The parts

**Spring Boot is built first and must work on its own.** The Go programs, the `jobs` table and connection
tickets are added only after the Spring project is complete (Phase 11).

```text
Browser / PWA ---- HTML + session cookie ----> Spring Boot :8081 ----+
Native app ------- JSON + JWT (later) -------> Spring Boot :8081     |
                                                                     v
Browser / PWA ---- SSE / WebSocket ----------> Go realtime :8082 -> PostgreSQL
                                                                     ^
                                               Go worker ------------+
```

| Part | Owns | Must not do |
|---|---|---|
| Spring Boot | Users, permissions, courses, quizzes, pages, API, all migrations | Slow work inside a web request |
| Go worker | Running jobs: emails, certificates | Decide who is allowed to do something |
| Go realtime | Open connections, live delivery, saving chat messages | Handle passwords or read the session cookie |
| PostgreSQL | All data, the job queue | - |

Both page controllers and API controllers call the same service classes. Business rules and permission checks
live in services, so neither path can skip them.

### Folders

```text
src/main/java/lms/app/
  advert/       application start class
  user/         users, roles, permissions, login
  course/       categories, courses, modules, lessons
  assessment/   quizzes, questions, attempts
  enrollment/   (Phase 6) enrollments, progress
  job/          (Phase 12) adds jobs for Go
  frontend/     page controllers
src/main/resources/db/migration/   (Phase 2) Flyway SQL
go/                                (Phase 12) one Go module, two programs
  cmd/worker/   cmd/realtime/   internal/
```

## 2. Roles and permissions

**A role is a starting template. The user's own permission list is what counts.**

| Table | Meaning |
|---|---|
| `user_roles` | Roles a user has (one or more) |
| `role_permissions` | Default permissions of each role; editable by an admin |
| `user_permissions` | What this user can actually do; editable per user |

```text
create user + choose role(s)
        -> copy defaults from role_permissions into user_permissions
        -> admin can add or remove permissions for that one user
```

| Action | Result |
|---|---|
| Create a user | At least one role is required; its defaults are copied |
| Add another role | Its defaults are added; duplicates are ignored |
| Edit one user's permissions | Only that user changes |
| Edit a role's defaults | Affects **future** assignments only; existing users stay the same |
| Remove a role | Removes its defaults from the user, except those another remaining role also gives |

Example: Asha gets the Teacher role and receives `course:create`. An admin removes it from Asha only.
Other teachers still have it, and Asha still has the Teacher role.

**Limit of this simple design:** the tables don't record *why* a user has a permission. Removing a role can
therefore remove a permission that was also added by hand, or leave one that has since been dropped from the
role's defaults. Show the admin a list of what will be removed, and let them adjust it before saving.

Copy defaults when assigning a role (tested on PostgreSQL 16, safe to repeat):

```sql
INSERT INTO user_permissions (user_id, permission_id)
SELECT :userId, rp.permission_id
FROM role_permissions rp
WHERE rp.role_id = :roleId
ON CONFLICT DO NOTHING;
```

Adding the role and copying its permissions must happen in one transaction.

### Checking permissions

- Check permissions, not roles: `@PreAuthorize("hasAuthority('course:create')")`.
- Load authorities from `user_permissions` only. **Never add `role_permissions` at login**, or a permission
  removed from one user would come back.
- Roles are for labels and choosing a dashboard.
- Also check ownership. `course:edit` lets teachers edit their own course; `course:edit-any` covers everyone's.
- After changing a user's permissions, end their sessions. A session keeps the permissions it had at login.
- An admin can't grant a permission they don't have, and the last user who can manage permissions can't lose that ability.

### Starting permissions

Names use `thing:action` and are stored in `permissions.name`.

| Permission | STUDENT | TEACHER | ADMIN |
|---|:-:|:-:|:-:|
| `course:view`, `course:enroll`, `quiz:attempt`, `chat:post` | ✓ | ✓ | ✓ |
| `course:create`, `course:edit`, `course:publish`, `quiz:manage` | | ✓ | ✓ |
| `course:edit-any`, `category:manage`, `enrollment:manage`, `chat:moderate`, `report:view` | | | ✓ |
| `user:manage`, `role:manage`, `permission:manage` | | | ✓ |

Public signup always gives `STUDENT`. Never accept a role from the signup form.

## 3. Login

### Web and PWA: session cookie

- Spring Security form login by email. Passwords are BCrypt hashes.
- Store email in lower case so `A@x.com` and `a@x.com` can't become two accounts.
- CSRF stays on. `th:action` adds the token to forms; HTMX requests send it as a header.
- Only `ACTIVE` users can log in. Show the same error for a wrong email and a wrong password.
- Cookie is `HttpOnly` and `SameSite=Lax`, plus `Secure` when using HTTPS.

### Native apps: JWT (Phase 10)

- A separate security filter chain for `/api/v1/**`: stateless, bearer token only, no session cookie.
  CSRF can be off there **because** cookies are not accepted.
- Access token lasts about 10 minutes. The refresh token is random, stored as a hash, and replaced on every use.
- If an old refresh token is used again, cancel that whole login.
- A permission change can take up to one access-token lifetime to reach a native app.

### Go realtime: connection ticket

Go never sees the session. The browser asks Spring for a ticket, then connects to Go with it.

| Ticket field | Value |
|---|---|
| `iss` / `aud` | `lms-spring` / `lms-realtime` |
| `sub` | User ID |
| `exp` | 60 seconds after creation |
| `jti` | Random ID; Go accepts it once |
| `rooms` | Course IDs whose chat the user may join |
| `can_post` | Whether the user has `chat:post` |

Spring signs with an RSA private key and Go checks with the public key. Go must accept only `RS256` and must
check `iss`, `aud` and `exp`. Tickets travel in the URL, so Go must not log the query string. Go closes each
connection after 15 minutes; the browser gets a new ticket and reconnects, so removed access ends by then.

## 4. Tables

IDs are `UUID` unless noted. Times are `timestamptz`. Tables marked **now** already exist as entities.

### Users

| Table | Main columns |
|---|---|
| `users` **now** | `id`, `email` unique, `password`, `full_name`, `phone`, `avatar_url`, `bio`, `address`, `status`, `created_at`, `updated_at`, `last_login` |
| `roles`, `permissions` **now** | `id`, `name` unique, `description`, `created_at` |
| `user_roles` **now** | `user_id`, `role_id`; both together are the primary key |
| `user_permissions` **now** | `user_id`, `permission_id`; both together are the primary key |
| `role_permissions` | `role_id`, `permission_id`; both together are the primary key |
| `refresh_tokens` (Phase 10) | `id`, `user_id`, `login_id`, `token_hash` unique, `expires_at`, `used_at`, `revoked_at` |

### Courses

| Table | Main columns |
|---|---|
| `course_categories` **now** | `id` bigint, `name` unique |
| `courses` **now** | `id`, `title`, `description`, `instructor_id`, `level`, `price`, `status`, `thumbnail_url`, times. Add `category_id`, `slug` unique, `enrollment_policy` |
| `modules` **now** | `id`, `course_id`, `title`, `order_index` |
| `lessons` **now** | `id`, `module_id`, `title`, `content_type`, `content_url`, `duration_minutes`, `order_index`. Add `body` for text lessons |
| `enrollments` | `id`, `user_id`, `course_id`, `status`, `due_at`, `enrolled_at`, `completed_at`; unique (`user_id`, `course_id`) |
| `lesson_progress` | `user_id`, `lesson_id`, `completed_at`; primary key (`user_id`, `lesson_id`) |
| `certificates` | `id`, `enrollment_id` unique, `code` unique, `file_path`, `issued_at` |

`enrollment_policy` makes the LMS universal:

| Value | Who can join |
|---|---|
| `OPEN` | Anyone with `course:enroll` |
| `PAID` | After an order is marked paid |
| `INVITE` | Someone with an invitation |
| `ASSIGNED` | Someone added by staff, optionally with `due_at` |

### Quizzes

`QuizEntity` currently stores `options` and `correctOptionIndex`, so a quiz can hold only one question's
answers. Phase 8 moves these to their own table.

| Table | Main columns |
|---|---|
| `quizzes` **now** | `id`, `lesson_id` unique, `title`, `pass_score` (percent). Remove `options`, `correct_option_index` |
| `questions` **now** | `id`, `quiz_id`, `question_text`, `type`. Add `points`, `order_index`, `accepted_answer` |
| `question_options` | `id`, `question_id`, `text`, `is_correct`, `order_index` |
| `quiz_attempts` **now** | `id`, `user_id`, `quiz_id`, `score`, `attempted_at`. Add `status`, `submitted_at` |
| `attempt_answers` | `id`, `attempt_id`, `question_id`, `option_id`, `text_answer`, `points_awarded` |

### Jobs, notifications, chat, payments

| Table | Main columns |
|---|---|
| `jobs` | See section 5 |
| `notifications` | `id` bigint, `user_id`, `title`, `body`, `link`, `created_at`, `read_at` |
| `chat_messages` | `id` bigint, `course_id`, `user_id`, `body`, `created_at`, `deleted_at` |
| `orders` | `id`, `user_id`, `course_id`, `amount`, `currency`, `status`, `provider_ref` unique, `created_at`, `paid_at` |

## 5. Spring to Go: the jobs table

Spring writes a job row **in the same transaction** as the business change. If the change is rolled back, the
job disappears too. This needs no separate message broker.

```sql
CREATE TABLE jobs (
  id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  type         text NOT NULL,
  payload      jsonb NOT NULL,
  status       text NOT NULL DEFAULT 'pending'
               CHECK (status IN ('pending','running','done','failed')),
  attempts     int NOT NULL DEFAULT 0,
  max_attempts int NOT NULL DEFAULT 5,
  run_at       timestamptz NOT NULL DEFAULT now(),
  locked_at    timestamptz,
  last_error   text,
  dedupe_key   text UNIQUE,
  created_at   timestamptz NOT NULL DEFAULT now(),
  finished_at  timestamptz
);
CREATE INDEX jobs_ready_idx ON jobs (run_at, id) WHERE status = 'pending';
```

A worker claims one job like this (tested: four workers claimed 200 jobs with no duplicates):

```sql
UPDATE jobs SET status = 'running', attempts = attempts + 1, locked_at = now()
WHERE id = (
  SELECT id FROM jobs
  WHERE status = 'pending' AND run_at <= now()
  ORDER BY run_at, id
  FOR UPDATE SKIP LOCKED
  LIMIT 1
)
RETURNING id, type, payload, attempts, max_attempts;
```

Rules:

- **Success:** set `done` and `finished_at`.
- **Failure:** set back to `pending` with a later `run_at` (for example 1, 2, 4, 8 minutes). At `max_attempts`, set `failed`.
- **Worker crashed:** jobs that stay `running` longer than 10 minutes are retried, or set to `failed` if no attempts remain.
  Every job must have a timeout shorter than that.
- **A job can run twice.** Make handlers safe to repeat; for example, check whether the certificate already exists.
- Payloads contain IDs, not passwords or full user records.

| Job type | Payload | Added when |
|---|---|---|
| `send_welcome_email` | `{"user_id": "..."}` | A user signs up |
| `send_due_reminder` | `{"enrollment_id": "..."}` | An assigned course is nearly due |
| `generate_certificate` | `{"enrollment_id": "..."}` | A course is completed |

The Go programs use their own PostgreSQL users with only the access they need, and never run migrations.

## 6. Security checklist

- Every page and API that changes data checks permission **and** ownership in the service.
- Never send correct quiz answers to the browser before submission. Grade on the server.
- Use `th:text` for user content, not `th:utext`. In Go, build HTML with `html/template`.
- Limit upload size and type, generate the stored filename, and keep uploads outside `static/`.
- Limit login attempts and chat message rate and size.
- The Go WebSocket accepts connections only from the LMS site's origin.
- Keep passwords and private keys out of Git. Use environment variables.
- The service worker must not cache logged-in pages.
