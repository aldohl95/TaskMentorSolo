# TaskMentor

[![CI](https://github.com/aldohl95/TaskMentorSolo/actions/workflows/ci.yml/badge.svg)](https://github.com/aldohl95/TaskMentorSolo/actions/workflows/ci.yml)

A web app that connects college students with professionals through **structured, task-based mentorship**.

Instead of an open-ended "will you be my mentor?", mentors publish a **task menu** of specific, time-boxed
services (for example *Resume Review, 30 min*) and students book exactly the help they need.

> **Status:** live on AWS since December 2026, with no real users yet. It's being prepared for a small test with volunteers at a
> community college. The Roadmap below lists what is left.

> **About this repository:** TaskMentor began as an idea for a class team project. This repository is a
> separate, solo project by [Tevita Mathias](https://github.com/aldohl95).

---

## ✨ What works today

- **Accounts:** register and sign in as a **student** or a **mentor**. The login is kept in a cookie
  that page scripts can't read. It ends after 24 hours, or when the browser closes.
- **Email verification:** signing up emails a link that works once, for 24 hours. Until it's opened while logged in to that
  account, the account sees only a "Check your email" page, and the API refuses everything that needs a login.
- **Who can join:** people with a college email sign up by themselves. Anyone else is told which address to write to, and an admin
  adds them on the Students page. Taking an address off the list doesn't end an account it already has.
- **Passwords:** at least 12 characters, with no rules about symbols. Common passwords, and your own email address, are refused.
- **Privacy notice:** to sign up, people say they're 18 or older and agree to a notice about what is kept and who sees it. The agreement
  unlocks once the notice is opened, and is saved with the notice's version and the time.
- **Help and privacy:** one page, open to anyone and linked from every other, with the support address, the rules, and the privacy
  notice.
- **Password reset:** "Forgot password?" emails a link that works once, for 60 minutes. Setting a new password signs out
  logins from before it, emails a note that the password was changed, and counts as verifying the email.
- **Login limit:** five wrong passwords for one email within 15 minutes of the first, and logging in to it is refused for
  15 minutes. Resetting the password ends the wait.
- **Finding your way:** Home leads with a student's next session, and Today with a mentor's. Mentors see their sessions as a week
  calendar (a list by day on phones). Every page has its own address, so the back button works and emails link to the right page.
- **Error reports:** if a page breaks, only that page shows a message, with "Try again"; any other page offers a
  reload. Built versions report crashes, uncaught errors, server errors (5xx) and unexpected replies to the API, which emails
  the owner once per problem. Reports never hold names, emails, IDs, typed text or error messages.
- **Role-based access:** students and mentors can only do what their role allows, and people can only see
  their own bookings and private profiles (covered by automated tests).
- **Profiles:** students and mentors each manage their own profile.
- **Mentor approval:** an admin approves each mentor, or refuses with a reason, before students can find or book them. A
  refused mentor can fix their profile and send it again.
- **Removing a mentor:** an admin removes an approved mentor with a reason that the mentor sees but students don't. Their
  upcoming sessions are cancelled, and the admin gets the list of students to contact. Only an admin can restore them.
- **Standing:** every mentor is a peer, professor or professional, shown to students. After approval, only an admin can
  change it.
- **Students who tutor:** a student can apply to tutor from their own account, with the same admin approval as other mentors.
  People with both roles switch between the Student and Mentor sides, and can't book a time they teach or teach a time they
  booked.
- **Tutoring:** mentors ask to tutor a course, such as Math 151, and an admin approves each one. The app then adds a tutoring
  task for it. An admin can withdraw an approval, and a mentor can drop a course.
- **Task menu:** mentors create, edit, and delete tasks with a title, description, duration (15-180 min), and
  category (resume review, mock interview, career advice, office hours).
- **Find a tutor:** students search by keyword, subject and course. Tutors come soonest first, 20 at a time, each with their next open
  time and next drop-in for the chosen course. Times that clash with the student's own sessions are left out.
- **Availability:** mentors publish weekly hours, in person or online, split into slots with a seat limit.
- **Drop-in sessions:** a mentor can publish group hours as drop-in. Students don't book; they turn up and check in with the
  session's code, which the tutor shows. Checking in needs a signed-in student with a profile. Students see a tutor's next
  five drop-ins, with the room or meeting link.
- **Tutoring hours:** after a tutoring session, its tutor logs the minutes and who came, within 7 days. Each student
  confirms their own hours or says they weren't there. An admin settles disputed rows, rows unanswered after 3 days, and
  sessions nobody came to. Confirmed and settled hours can't change, and every change is recorded.
- **Hours reports:** tutors see their own report for any dates, and admins see everyone's with a filter by tutor. Each row is
  one student at one session, with their name, plus a line for unverified walk-ins. Two totals: student-minutes
  (each confirmed row) and tutor-minutes (each session once). Both download as a CSV that spreadsheets can't run as formulas.
- **Courses per group session:** a mentor can limit a group session to chosen courses, and change that week by week. If that
  leaves out someone who already booked, the mentor chooses whether to keep or cancel those bookings.
- **Shortening hours:** from any upcoming session, a mentor picks a new start and end for that day or for that day and every
  later one, or ends those weekly hours from that session on. They see which sessions and bookings it cancels before
  saving, and give students a reason. Sessions starting within the hour are kept. A student whose booking a mentor
  cancelled gets a button to book another time with them.
- **Moving sessions:** from any upcoming session, a mentor moves that session, that day, or that day and every later day
  to a new date or weekday and start time. Bookings move with the sessions; students see that it moved and can cancel any
  time before it starts, and see a warning if it now overlaps another of their bookings.
- **Booking:** students choose a topic, pick an open slot that allows it, and are confirmed immediately. Simultaneous requests cannot overfill a slot,
  and a student cannot hold overlapping bookings or more than 8 upcoming ones.
- **Cancelling:** students can cancel until 2 hours before an in-person session or 1 hour before an online one, and are
  warned when a booking is already past that point.
- **Private contact details:** the mentor's email and a booked session's meeting link are shown only to students with an active
  booking, and are hidden once the session ends. An online drop-in's link is shown to every student with a verified email.
- **Confirmations and reminders:** booking emails the student the time, place or link, and the last time to cancel. They're
  reminded 24 hours and 1 hour before. A reminder whose moment had passed when they booked is skipped, and a moved session
  gets new ones.
- **Email to students:** when a mentor cancels, shortens, moves or changes a session, drops a course, or an admin removes
  the mentor or withdraws a course, each affected student gets one plain-text email listing their sessions. A mentor's
  reason is included; an admin's never is. Move emails carry the meeting link and the mentor's email. Emails are saved
  with the change and sent every 30 seconds, with retries for about a day.
- **Email to mentors:** an admin's decisions email the mentor: approved (naming courses still waiting), refused,
  removed (listing the cancelled sessions), restored, and a course approved, refused or withdrawn (listing cancelled
  bookings and the sessions it paused). The admin's exact reason is included. A mentor's own changes send nothing. Mentors
  are also emailed each booking and each cancellation by a student, and once a day, 24 hours before the day's first session,
  a list of that day's booked sessions and drop-ins. If that list can't be sent before the first session, a new one covers
  the rest of the day.
- **Clear API errors:** consistent status codes and error format (see API conventions below).

## 🧰 Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security (JWT with jjwt), Spring Data JPA |
| Database | PostgreSQL, Flyway migrations |
| Frontend | TypeScript, React 19, Vite, Tailwind CSS 4, React Router, Axios, TanStack Query |
| Hosting | AWS: CloudFront, WAF, Fargate, RDS and SES, set up with Terraform and released from GitHub Actions |
| Testing | JUnit 5, Spring MockMvc, Testcontainers (real PostgreSQL), Node's built-in test runner, Vitest and Testing Library (screens) |

```
backend/taskmentor/   Spring Boot API (controller -> service -> repository, DTOs, security, exceptions)
frontend/             React single-page app
infra/                AWS setup (Terraform) and releases
```

## 🗺️ Roadmap

Done:
- [x] Authentication, profiles, task menus, mentor search
- [x] Mentor standing, and approval by an admin
- [x] Removing and restoring an approved mentor
- [x] Tutoring by course: subjects, course approval, and search by subject and course
- [x] Group sessions that list the courses they cover
- [x] Students who apply to tutor from their own account, with a Student / Mentor switch
- [x] Weekly availability with in-person or online slots, instant booking, and seat limits
- [x] Secrets kept out of source control; the API refuses to start without a strong JWT secret
- [x] Correct HTTP status codes, role and ownership checks, and an automated API test suite
- [x] Versioned database migrations (Flyway) and a one-command local database (Docker Compose)
- [x] Continuous integration: lint, tests, and build on every pull request
- [x] Shortening and cancelling published slots, and drop-in hours
- [x] Moving published slots
- [x] Tutored hours: the tutor logs them, each student confirms, and an admin settles disputes
- [x] Tutored-hours reports that tutors and admins can export
- [x] Email to students when someone else cancels or moves their booking
- [x] Email to mentors about an admin's decisions on their account and courses
- [x] Booking confirmations, reminders, and email to mentors when a student books or cancels
- [x] Redesigned pages, with a week calendar for mentors and a menu bar on phones
- [x] Password reset by emailed link
- [x] Email verification by emailed link
- [x] Limit on login attempts
- [x] Login kept in a cookie that page scripts can't read
- [x] Frontend error reports, emailed to the owner
- [x] Sign-up limited to college emails and approved addresses, with longer passwords
- [x] Deployment to AWS as code, with a release button, daily backups and alerts
- [x] Limits by network address, and a Content-Security-Policy
- [x] Sign-up for adults only, with a recorded agreement to a privacy notice

Next:
- [ ] Tests on real phones, in Safari and Firefox, and with a screen reader
- [ ] Deleting accounts that never verify, and tested steps for deleting a person's data
- [ ] A small test with volunteers
- [ ] Calendar invites

---

## 💻 How to Run

**Prerequisites:** Java 21+, Node.js 24+, and either a local PostgreSQL 16+ or Docker (Docker is also needed to run the backend tests).

### 1. Clone the repository
```bash
git clone https://github.com/aldohl95/TaskMentorSolo.git
cd TaskMentorSolo
```

### 2. Backend setup (Spring Boot)
Configure secrets first. They are never committed: they are read from environment variables, or from a
gitignored `backend/taskmentor/.env` file for local development.

```bash
cp backend/taskmentor/.env.example backend/taskmentor/.env
```

Edit `.env` and set `DB_PASSWORD` and `JWT_SECRET`. The rest already works for development:

| Variable | Required | Description |
|---|---|---|
| `DB_URL` | no | JDBC URL (default `jdbc:postgresql://localhost:5432/TaskMentorSolo`; use port `5433` for the Docker database) |
| `DB_USERNAME` | no | Database user (default `postgres`) |
| `DB_PASSWORD` | **yes** | Database password |
| `JWT_SECRET` | **yes** | Token signing key, at least 32 bytes. Generate with `openssl rand -base64 64` |
| `JWT_EXPIRATION_MS` | no | How long a login lasts, in ms (default 24h) |
| `LOGIN_COOKIE_SECURE` | no | Send the login cookie only over HTTPS (default `true`). `.env.example` sets `false`, because Safari may refuse the cookie on `http://localhost`. Never turn it off in production |
| `SHOW_SQL` | no | Log SQL statements (default `false`) |
| `CAMPUS_TIMEZONE` | no | Timezone for published slots (default `America/Los_Angeles`) |
| `SIGN_UP_EMAIL_DOMAINS` | **yes** | Who can sign up: the part of college emails after the `@`, comma-separated and in lowercase, such as `college.edu,students.college.edu`. `*` lets anyone in; never use it in production |
| `SUPPORT_EMAIL` | **yes** | Where people write for help, or to ask to join with another address. Shown in the app |
| `BOOKING_MAX_UPCOMING` | no | Upcoming bookings one student can hold (default `8`) |
| `BOOKING_CANCEL_NOTICE_IN_PERSON` | no | Notice needed to cancel an in-person booking (default `2h`) |
| `BOOKING_CANCEL_NOTICE_ONLINE` | no | Notice needed to cancel an online booking (default `1h`) |
| `BOOKING_MENTOR_CANCEL_NOTICE` | no | Notice a mentor needs to cancel a session (default `1h`) |
| `ALLOWED_ORIGINS` | in production | Comma-separated addresses the site is served from (default `http://localhost:5173,http://localhost:3000`). The API refuses every change, logging in included, from any other address, even when the site and API share one |
| `PORT` | no | Port the API listens on (default `8080`) |
| `MAIL_HOST`, `MAIL_PORT` | no | SMTP server for email (default `localhost:1025`, the Mailpit inbox from Docker Compose) |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | no | SMTP login, if the server needs one (empty by default) |
| `MAIL_SMTP_AUTH`, `MAIL_STARTTLS` | no | Turn on SMTP login and STARTTLS (default `false`); production SMTP such as SES needs both |
| `MAIL_FROM` | no | No-reply address emails are sent from (default `no-reply@taskmentor.local`) |
| `APP_URL` | no | Address of the site, used for links in emails (default `http://localhost:5173`) |
| `EMAIL_JOB_ENABLED` | no | Every 30 seconds, queue reminders that are due, send queued emails, and delete old emailed links, login counts and error reports (default `true`) |
| `ERROR_REPORTS_EMAIL` | no | Who is emailed about each new frontend error. Empty by default: errors are saved, but nobody is emailed |

The backend refuses to start if `JWT_SECRET` is missing or too short, or if `SIGN_UP_EMAIL_DOMAINS` or `SUPPORT_EMAIL` is missing.

Then provide a database, either way, from the project's root folder:

```bash
# A) a PostgreSQL you already run on port 5432
createdb TaskMentorSolo

# B) a throwaway PostgreSQL in Docker (host port 5433); also set DB_URL=jdbc:postgresql://localhost:5433/TaskMentorSolo in .env
docker compose --env-file backend/taskmentor/.env up -d --wait
```

The Docker command also starts Mailpit, which catches every email the backend sends: open http://localhost:8025 to read them.

Start the API:

```bash
cd backend/taskmentor
./mvnw spring-boot:run      # API on http://localhost:8080
```

### 3. Frontend setup (React + Vite)
In a second terminal, from the project's root folder:

```bash
cd frontend
npm install
npm run dev                 # http://localhost:5173
```

The frontend calls the API at `/api` on its own address. In development, Vite forwards `/api` to `http://localhost:8080`.
When deployed, whatever serves the site must route `/api` to the backend. [`infra`](infra/README.md) does that on AWS.

### 4. Create the first admin
Admins approve mentors, so nobody can mentor until there is one. The app has no way to make someone an admin; it's done
once, by hand, in the database:

1. If your address isn't in `SIGN_UP_EMAIL_DOMAINS`, let it sign up first, in lowercase:
   ```sql
   INSERT INTO allowed_emails (email, added_at) VALUES ('you@example.com', now());
   ```
2. Sign up in the app with a new account for this, and open the link it emails you. An admin account shows only the admin
   page.
3. Run this against the database, with that account's email in lowercase (emails are stored that way):
   ```sql
   INSERT INTO user_roles (user_id, role)
   SELECT user_id, 'ADMIN' FROM users WHERE email = 'you@example.com'
   ON CONFLICT DO NOTHING;
   ```
   It should report one row added (`INSERT 0 1`). `INSERT 0 0` means the email wasn't found, or is already an admin.
4. Sign out and sign in again.

### 5. Checks
From the project's root folder:

```bash
(cd backend/taskmentor && ./mvnw test)     # needs Docker running
(cd frontend && npm run lint && npm test && npm run build)
```

GitHub Actions ([`ci.yml`](.github/workflows/ci.yml)) runs these on every pull request and on every push to `main`. It also builds
and starts the server package, and checks the AWS setup.

The backend tests call the real HTTP API against a throwaway PostgreSQL 16 container
([Testcontainers](https://testcontainers.com)), so they need neither your local database nor `.env`.
On macOS with Docker Desktop, if the tests report "Could not find a valid Docker environment", point
Testcontainers at Docker Desktop's socket: `export DOCKER_HOST=unix://$HOME/.docker/run/docker.sock`.

### 6. Build the server package
```bash
docker build -t taskmentor-server backend/taskmentor
```

The image holds only the server. It listens on port 8080 (`PORT` changes it), runs as a user without admin rights, and reads its
settings from environment variables with the names in [`.env.example`](backend/taskmentor/.env.example). It never contains your
`.env`. CI builds it and checks that it starts.

### 7. Reading an error report
A report names positions in the built code. To turn them into source lines, check out the version it names, run `npm ci`,
then:
```bash
cd frontend && npm run trace -- index-AbCd1234.js:78:48668
```
It builds that version in a temporary folder, and stops if the built file's name differs from the report's.

## 🔌 API conventions

Errors are [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details
(`Content-Type: application/problem+json`):

```json
{"status": 409, "title": "Conflict", "detail": "Email already registered. Log in or reset your password."}
{"status": 400, "detail": "Validation failed", "errors": {"email": "Invalid email format"}}
```

Signing up and logging in set the login cookie: `HttpOnly`, `Secure`, `SameSite=Strict`, for `/api` only, gone when the browser
closes. The replies hold the account's details and `expiresAt`, but never the token. The cookie is the only way to log in to the
API; an `Authorization` header is ignored. `POST /api/auth/logout` answers 204 and clears the cookie, with or without a working
login. It ends the login in that browser only; a password reset ends every login.

Every `POST`, `PUT` and `DELETE` must carry an `Origin` header from `ALLOWED_ORIGINS`, or it is a 403 "TaskMentor can't accept changes from
this address." Browsers add the header themselves; scripts and tools such as `curl` must set it.

Emails are stored trimmed and in lowercase, so sign-up and login ignore capitals and
surrounding spaces: `Maya@College.edu` and `maya@college.edu` are the same account.

Five wrong passwords for one email within 15 minutes of the first block logging in to it for 15 minutes from the fifth,
even with the right password: 429 "Too many wrong passwords for this email. Try again in 12 minutes, or reset your
password." Emails with no account answer the same way. A successful login clears the count, a completed password reset
ends the wait, and logins that are already open keep working. The emails tried are kept for about a day after the last
try.

Only the domains in `SIGN_UP_EMAIL_DOMAINS`, matched exactly, and the addresses an admin allowed can sign up. Any other address is a 400
that says so and names `SUPPORT_EMAIL`. A new password, at sign-up or reset, needs 12 characters and at most 72 bytes (an accented letter
takes two). It can't be the account's email or in
[`common-passwords.txt`](backend/taskmentor/src/main/resources/common-passwords.txt), ignoring capitals.

Sign-up also needs `"adult": true` and `"noticeVersion"`, the version of the tester privacy notice the person was shown; without either
it's a 400 and no account is made. Each agreement is saved in `notice_agreements` with its version and time, and goes when the account
does. The page keeps the agreement locked until the notice is opened. The notice's text is in `TesterNotice.tsx`: when it changes,
raise `NOTICE_VERSION` and its date in `testerNotice.ts`, and email the people who already joined, because only new accounts are asked.

Password reset needs no login:

| Endpoint | Body | Notes |
|---|---|---|
| `POST /api/auth/forgot-password` | `{"email": "..."}` | 202 with no body for any well-formed email, so it never says whether an account exists (a malformed email is a 400 with field errors). A real account gets a link to `APP_URL/reset-password#token=...`; at most 3 links per account per hour |
| `POST /api/auth/reset-password` | `{"token": "...", "password": "..."}` | 204. The password follows sign-up's rules. A link that is expired, used or unknown is a 400 "This link has expired or was already used." A reset uses up the account's other reset links, and every login from before the second of the reset gets a 401. The reply also clears the login cookie |

A new account is logged in but unverified: `"emailVerified": false` in the sign-up and login replies. Until its email is
verified, every endpoint that needs a login is a 403 "Verify your email first", except these three:

| Endpoint | Body | Notes |
|---|---|---|
| `POST /api/auth/verify-email` | `{"token": "..."}` | 200 with `{"result": "VERIFIED"}`, or `"ALREADY_VERIFIED"` for an old link on a verified account. An expired, used or unknown link is a 400. Someone else's link is a 409 and isn't used up |
| `GET /api/auth/email-verification` | | `{"verified": true}` or `false` |
| `POST /api/auth/email-verification` | | 202, and emails another link to `APP_URL/verify-email#token=...`. 409 once verified; 429 past 3 emails an hour, the sign-up email included |

Only a SHA-256 hash of each link's secret is stored, and links are deleted 30 days after they expire.

`GET /api/help` needs no login and gives the support address: `{"supportEmail": "..."}`.

Two addresses say whether the server is working. They need no login and never say why something failed:

| Endpoint | Notes |
|---|---|
| `GET /api/health` | 200 with `"status": "UP"` when the server and its database work, or 503 with `"DOWN"`. A database that can't be reached takes about 30 seconds to report. For an uptime check, so it answers `HEAD` too |
| `GET /api/health/liveness` | The server alone. For whatever restarts the server, because a restart can't fix the database |

`POST /api/error-reports` takes frontend error reports and needs no login. It answers 202 with no body whether a report was
saved, counted or dropped, and 400 if any value isn't in the expected form. Reports of the same problem in the same version
share one row in `error_reports`, with a count. Each 24 hours at most 50 new problems are saved and 10 emailed. Problems are
deleted 30 days after they were last seen.

| Status | Meaning |
|---|---|
| `200` | Success (including a profile update) |
| `201` | Created: register, create task, create booking, add a subject, ask for a course, first save of a profile (`Location` header on tasks and bookings) |
| `202` | Asked for a password reset link (always, whether or not the account exists), or for another verification email |
| `204` | Deleted a task, cancelled a course request, logged out, or reset a password |
| `400` | Invalid input (field errors in `errors`), or a request that makes no sense (e.g. a task from a different mentor) |
| `401` | Missing, invalid, or expired login cookie; wrong email or password |
| `403` | Logged in, but the email isn't verified yet, or the role or ownership does not allow it (e.g. a student creating a task). Also any change that doesn't come from an address in `ALLOWED_ORIGINS` |
| `404` | Not found, or hidden from you (other people's bookings and student profiles) |
| `409` | Conflicts with current state: duplicate email, session full, overlapping booking, too late to cancel, profile not completed or not approved yet, mentor removed, standing already approved, or something changed since you looked |
| `429` | Too many wrong passwords for an email, or too many verification emails in an hour; try again later. On the live site, also too many requests from one network address |

Profiles are saved with `PUT /api/students/profile` and `PUT /api/mentors/profile` (201 the first time,
200 afterwards). A mentor's needs a `standing` and the fields that go with it:

| `standing` | Required fields |
|---|---|
| `STUDENT` | `major`, `gradYear` |
| `PROFESSOR` | `department` |
| `PROFESSIONAL` | `roleTitle`, `company` |

To send a refused profile again, include the reason you were given as `refusalReasonSeen`. Otherwise the answer is a 409,
so a refusal can't be wiped before it's read. A removed mentor can't save their profile at all. Their reason is also in
`refusalReason`.

Admins only:

| Request | Body | What it does |
|---|---|---|
| `GET /api/admin/mentors?status=WAITING` | | Lists mentors who are `WAITING`, `APPROVED`, `REFUSED` or `REMOVED` |
| `POST /api/admin/mentors/{mentorId}/approve` | `{"standing": "PROFESSOR"}`, as the admin saw it | Approves; 409 if the standing has changed |
| `POST /api/admin/mentors/{mentorId}/refuse` | `{"reason": "..."}` | Refuses; the mentor reads the reason |
| `POST /api/admin/mentors/{mentorId}/remove` | `{"reason": "..."}` | Removes an approved mentor and cancels their sessions that haven't started. Returns the mentor and the cancelled bookings to follow up |
| `POST /api/admin/mentors/{mentorId}/restore` | | Approves a removed mentor again; cancelled sessions stay cancelled |
| `GET`, `POST /api/admin/subjects` | `{"name": "Math"}` | Lists every subject, or adds one |
| `PUT /api/admin/subjects/{subjectId}/name` | `{"name": "Maths"}` | Renames a subject, and its tutoring tasks |
| `PUT /api/admin/subjects/{subjectId}/retired` | `{"retired": true}` | Retires a subject, or brings it back |
| `GET /api/admin/courses` | | Lists approved mentors' course requests that are waiting |
| `POST /api/admin/courses/{courseId}/approve` | | Approves a course and adds its tutoring task; 409 until its mentor is approved |
| `POST /api/admin/courses/{courseId}/refuse` | `{"reason": "..."}` | Refuses; the mentor reads the reason |
| `POST /api/admin/courses/{courseId}/withdraw` | `{"reason": "..."}` | Takes an approval back and cancels that course's upcoming bookings, even if the mentor dropped it and kept them. Returns them to follow up |
| `PUT /api/admin/mentors/{mentorId}/standing` | `{"standing": "PROFESSIONAL"}` | Changes an approved mentor's standing and clears the old one's fields |

A student applies to tutor by saving a mentor profile with `PUT /api/mentors/profile` and `"standing": "STUDENT"`. They need a saved
student profile first (409 otherwise). The first save adds the mentor role; any other standing is a 400 until they're approved.
`GET /api/mentors/profile` is open to students too, and returns 404 until they apply. Booking a time you teach, or publishing over a
session you booked, is a 409.

Mentors manage their own courses:

| Request | Body | What it does |
|---|---|---|
| `GET /api/subjects` | | Lists the subjects open to new requests |
| `GET`, `POST /api/mentors/courses` | `{"subjectId": 1, "number": "151"}` | Lists your courses, or asks for one |
| `DELETE /api/mentors/courses/{courseId}` | | Cancels a request that's still waiting |
| `POST /api/mentors/courses/{courseId}/drop` | `{"keepBookings": true}` or `{"cancelReason": "..."}` | Drops an approved course, keeping or cancelling its upcoming bookings; 409 if it has some and you didn't choose |

Mentors choose what their group sessions cover:

| Request | Body | What it does |
|---|---|---|
| `POST /api/availability` | The weekly hours, and `"courseIds": [1, 2]` to limit them | Publishes a session for each week. Leaving `courseIds` out means any topic; an empty list is a 400, and so is any list for one-on-one hours |
| `GET /api/availability/slots/{slotId}/topics/uncovered?scope=DAY&courseIds=1,2` | | The upcoming bookings a change wouldn't cover, and how many start too soon to cancel |
| `PUT /api/availability/slots/{slotId}/topics` | `{"scope": "DAY", "courseIds": [1, 2], "seenBookingIds": [9], "cancelReason": "..."}` | Changes what students can book. `scope` is `SESSION`, `DAY` or `LATER`. Leaving `courseIds` out means any topic, and leaving `cancelReason` out keeps the bookings. 409 if the uncovered bookings aren't exactly `seenBookingIds` |

Mentors shorten their hours, or end them from a session on. Each session in `GET /api/availability/slots` carries its
weekly hours as `weeklyHours: {"from": "10:00", "to": "12:00", "sessionMinutes": 30}`:

| Request | Body | What it does |
|---|---|---|
| `GET /api/availability/slots/{slotId}/shorten?scope=LATER&startTime=10:00&endTime=11:00` | | The sessions it would cancel, the ones kept because they start within the hour, and the bookings it would cancel |
| `POST /api/availability/slots/{slotId}/shorten` | `{"scope": "LATER", "startTime": "10:00", "endTime": "11:00", "seenBookingIds": [9], "cancelReason": "..."}` | Cancels the sessions of the same weekly hours outside the new times, on that day (`DAY`) or that day and later (`LATER`). The times must be session edges inside the hours, remove something, and leave a session on each day (400). A reason is needed when bookings are cancelled |
| `GET`, `POST /api/availability/slots/{slotId}/end-hours` | `{"seenBookingIds": [9], "cancelReason": "..."}` | Previews or cancels this session and every later one of the same weekly hours. A reason is always needed |

Both keep sessions starting within the mentor notice (1 hour), and are a 409 if every session they would cancel starts
within it (the preview too), if the bookings to cancel aren't exactly `seenBookingIds`, or if the mentor isn't approved.
A booking carries `canBookAgain`: true when its mentor cancelled it, the session hasn't started and the mentor is still
approved.

Mentors move sessions too:

| Request | Body | What it does |
|---|---|---|
| `GET /api/availability/slots/{slotId}/move?scope=LATER&dayOfWeek=THURSDAY&startTime=15:00` (or `&date=2027-02-05` for `SESSION` and `DAY`) | | The sessions it would move, the ones kept because the old or new time is within the hour, and the bookings that move with them |
| `POST /api/availability/slots/{slotId}/move` | `{"scope": "LATER", "dayOfWeek": "THURSDAY", "startTime": "15:00", "seenBookingIds": [9]}` | Moves the chosen session to the new time; the others in scope keep their places in the day. `LATER` moves each later week to that weekday of the same week. Moved sessions get their own weekly hours. 400 if the times reach midnight or are in the past; 409 on an overlap with the mentor's sessions or their own bookings (the preview too), if none can move within the notice, or if the bookings aren't exactly `seenBookingIds` |

A student who booked before a session's latest move can cancel it any time before it starts, and sees `movedAt` on the
booking. In a student's list, `overlapsBookingIds` names their other active bookings it now overlaps.

A session whose `coursesOnly` is true and whose `courses` is empty is paused. Students can't see or book it.

Deleting a task hides it, so bookings already made keep its name.

Students find tutors with `GET /api/mentors/directory?keyword=&subjectId=1&courseNumber=151&size=20`. It sorts them by their
`nextOpen` time or `nextDropIn`, whichever is sooner, and `more` says whether there are others. `size` is 1 to 500, 20 if left out.
`GET /api/mentors/{mentorId}/drop-ins`, also for students, lists a tutor's next five drop-ins. Neither returns a check-in code, and a
meeting link is there only for drop-ins. Anyone logged in can list the subjects and courses to choose from with `GET /api/subjects/tutored`, and
open one tutor's details with `GET /api/mentors/{mentorId}/profile`. Nothing about tutors is public.

Students list a mentor's open slots with `GET /api/mentors/{mentorId}/slots`, which leaves out times that clash with their
own sessions, book one with `POST /api/bookings`, and cancel with `POST /api/bookings/{bookingId}/cancel`. Booking a topic
the session doesn't allow is a 409, and so is booking a drop-in. Students check in to a
drop-in with `POST /api/check-ins` and `{"code": "..."}`; a wrong code is a 404, and outside the window from 15 minutes
before to 15 minutes after the session it's a 409. Repeating a cancel is safe: it returns the cancelled booking and frees the
seat only once.

Hours for tutoring sessions:

| Request | Who | Body | What it does |
|---|---|---|---|
| `GET /api/availability/hours` | Mentor | | Your sessions that ended in the last 7 days and can be logged, with their tutoring students, check-ins and any log. Older logged sessions stay while a row is undecided or was decided in the last 7 days, so you see the outcome; `open` says whether the log can still change |
| `POST`, `PUT /api/availability/slots/{slotId}/hours` | That session's mentor | `{"minutes": 30, "presentBookingIds": [9], "walkIns": 0}` | Logs the session once, or changes the log. 409 before the end, after 7 days, once a student has confirmed (for the minutes and adding people), or once an admin has settled it. Only rows still waiting can be removed. Walk-ins are for drop-ins only |
| `GET /api/attendance/mine` | Student | | Your attendance rows, with the minutes logged |
| `POST /api/attendance/{attendanceId}/confirm`, `/dispute` | That student | | Answers a waiting row once |
| `GET /api/admin/attendance` | Admin | | Disputed rows, rows unanswered after 3 days, and sessions nobody came to |
| `POST /api/admin/attendance/{attendanceId}/confirm`, `/reject` | Admin | `{"reason": "..."}` to reject | Settles a row for good; the tutor and student read the reason |
| `POST /api/admin/hours/{hourLogId}/confirm`, `/reject` | Admin | `{"reason": "..."}` to reject | Settles a session nobody came to. An empty drop-in waits until check-in closes |
| `GET /api/reports/hours?from=2026-12-01&to=2026-12-31` | Mentor | | Your report: one row per student at your logged sessions in those dates (campus time, both ends included), lines for sessions nobody came to and for walk-ins, and the two totals. Without dates it covers this month so far on campus, and the response says which dates it used. 400 if `from` is after `to`, or the dates are a year or more apart |
| `GET /api/reports/hours.csv?from=&to=` | Mentor | | The same as a CSV file |
| `GET /api/admin/reports/hours?from=&to=&mentorId=` and `.csv` | Admin | | Everyone's report with the tutor's name, or one tutor's with `mentorId` |
| `GET`, `POST /api/admin/allowed-emails` | Admin | `{"email": "..."}` | Lists the other addresses that can sign up, with whether each has, or allows one more. Allowing one twice is harmless |
| `DELETE /api/admin/allowed-emails/{allowedEmailId}` | Admin | | Takes it off the list. An account it already has keeps working |

## 🗄️ Database migrations

The schema is managed by [Flyway](https://flywaydb.org). The migrations in
`backend/taskmentor/src/main/resources/db/migration` run automatically on startup, and Hibernate only
*validates* that the entities match the schema (`ddl-auto=validate`), so a mismatch fails fast at startup.

- To change the schema, add a new `V<next>__short_description.sql`. **Never edit a migration that has been applied.**
- Enum-valued columns have `CHECK` constraints, so adding an enum value needs a migration that replaces the constraint.
- Column sizes match the request validation limits (`@Size`), and a test sends every field at its maximum length.
- `V15` lowercases existing emails. If two local accounts differ only in capitals or surrounding spaces, startup stops
  and names the email: recreate the database as below.
- `V17` leaves existing accounts unverified. Log in and open the emailed link ("Send another email" sends one; locally it
  arrives in Mailpit).

A database created before Flyway was added (by Hibernate's `ddl-auto=update`) cannot be adopted, and startup
stops with Flyway's "non-empty schema" error. Drop and recreate your local one:

```bash
dropdb TaskMentorSolo && createdb TaskMentorSolo     # local PostgreSQL
docker compose down --volumes                        # Docker database
```
