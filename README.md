# Campus Damaged Properties Complaint & Maintenance System

A full-stack web app for reporting and tracking campus property damage.
Students log complaints, maintenance staff action them, admins oversee
everything from one dashboard.

- **Frontend:** HTML5, CSS3, vanilla JavaScript
- **Backend:** Java (built-in `com.sun.net.httpserver` — no Tomcat, Maven, or
  Spring required, see note below)
- **Database:** MySQL

---

## Why no Tomcat / Maven?

The original spec called for Java Servlets/JSP, which normally means setting
up Tomcat and a Maven/Gradle build just to get dependencies. To make this
**runnable with one click in VS Code** — no server installs, no build tool,
no internet access needed to fetch packages — this version uses Java's
built-in HTTP server instead. It's still plain Java (Servlets-style request
handlers, JDBC, sessions), just packaged so `Main.java` **is** the server.

Two small jars are bundled in `lib/` (the MySQL/MariaDB JDBC driver and the
Gson JSON library) — that's the only "dependency setup" required.

**If your coursework specifically requires Tomcat/Servlets/JSP**, the
`handlers/` classes map almost 1:1 onto `HttpServlet` classes — say so and
I'll convert the project; the DAO/model/database layer doesn't change.

---

## Prerequisites

1. **Java JDK 17 or newer** — `java -version` to check.
2. **MySQL Server 8.x** (or MariaDB) — running locally.
3. **VS Code** with the **[Extension Pack for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-java-pack)** installed (gives you the Run/Debug buttons this project's `.vscode` config relies on).

---

## 1. Set up the database

With MySQL running, load the schema (creates the database, tables, and an
app-specific DB user):

```bash
mysql -u root -p < database/schema.sql
```

> **Windows / PowerShell users:** PowerShell doesn't support `<` for file
> redirection the way bash does — you'll get a `ParserError` about the `<`
> operator. Use this instead:
> ```powershell
> Get-Content database/schema.sql | mysql -u root -p
> ```
> (Or switch the VS Code terminal dropdown to "Command Prompt" instead of
> PowerShell, where the original `<` version works as-is.)

This creates a MySQL user `campus_app` / `campus_pass123` scoped to the
`campus_maintenance` database, using whatever auth plugin your MySQL
installs by default (usually `caching_sha2_password` on MySQL 8.x). The app's
JDBC connection string already includes `allowPublicKeyRetrieval=true` so it
works with that plugin out of the box — no manual auth-plugin changes
needed. If you'd rather use your own DB user/password, see
[Configuration](#configuration) below.

## 2. Open and run in VS Code

1. Open the `campus-maintenance-system` folder in VS Code.
2. Make sure the **Extension Pack for Java** is installed — VS Code will
   auto-detect this as an "unmanaged" Java project and pick up the jars in
   `lib/` automatically (that's what `.vscode/settings.json` does).
3. Open `src/com/campus/Main.java`.
4. Click **Run** above the `main` method (or press `F5`).
5. You should see in the terminal:
   ```
   Campus Maintenance System running:
   http://localhost:8080
   ```
6. Open **http://localhost:8080** in your browser.

The first time it runs, it seeds three demo accounts and one sample
complaint automatically (see below).

### Running without VS Code (command line)

macOS/Linux:
```bash
javac -cp "lib/mariadb-java-client.jar:lib/gson.jar:lib/javax.mail.jar:lib/javax.activation.jar" -d build/classes $(find src -name "*.java")
java  -cp "build/classes:lib/mariadb-java-client.jar:lib/gson.jar:lib/javax.mail.jar:lib/javax.activation.jar" com.campus.Main
```

Windows (PowerShell):
```powershell
Get-ChildItem -Recurse -Filter *.java src | ForEach-Object { $_.FullName } > sources.txt
javac -cp "lib/mariadb-java-client.jar;lib/gson.jar;lib/javax.mail.jar;lib/javax.activation.jar" -d build/classes "@sources.txt"
java  -cp "build/classes;lib/mariadb-java-client.jar;lib/gson.jar;lib/javax.mail.jar;lib/javax.activation.jar" com.campus.Main
```

---

## Demo accounts

Password for all three is **`Passw0rd!`**

| Role  | Email                | 
|-------|-----------------------|
| Student | student@campus.edu |
| Maintenance Staff | staff@campus.edu |
| Admin | admin@campus.edu |

New students can also self-register from the login page — **registration
requires a real Gmail address** (validated on both the form and the backend),
since that's where the "complaint resolved" email actually gets sent. The
three demo accounts above are seeded directly into the database and use
`@campus.edu` purely for convenience; they bypass that check since they're
not created through the registration form. Staff/Admin accounts are created
by an admin from **Manage Users → Add Staff/Admin** and aren't restricted to
Gmail.

---

## Email notifications (SMTP)

By default the app runs with **no email** — in-app notifications (the bell
icon) still work fine. To also send a real email when a complaint is
resolved, you need to give the app your SMTP credentials (e.g. a Gmail app
password) one way or another. There are two ways to do that:

### Option A — config.properties (recommended)

A local, plain-text file that lives only on your machine, never gets
committed to git, and is never passed to me or anyone else. This is the
easiest way and means you never touch VM args or launch.json again.

1. In the project folder, copy **`config.properties.example`** to a new file
   named **`config.properties`** (VS Code: right-click the file → Copy, then
   Paste, then rename it).
2. Open `config.properties` and fill in your real Gmail address and
   [App Password](https://myaccount.google.com/apppasswords) (see below for
   how to get one) in place of the placeholder text.
3. Save the file.
4. Run the app the normal way — **just the plain "Run Campus Maintenance
   System"** config, no special VM args needed. It's picked up automatically.

### Option B — VM arguments / launch.json

If you'd rather not have a config file at all, pass SMTP settings as Java
system properties directly, either via the **"Run with Email Notifications
(edit me)"** launch config in `.vscode/launch.json`, or on the command line:

```bash
java -Dsmtp.host=smtp.gmail.com \
     -Dsmtp.port=587 \
     -Dsmtp.username=you@gmail.com \
     -Dsmtp.password=your16charapppassword \
     -Dsmtp.from=you@gmail.com \
     -Dsmtp.fromName="Campus Maintenance Desk" \
     -cp "build/classes:lib/mariadb-java-client.jar:lib/gson.jar:lib/javax.mail.jar:lib/javax.activation.jar" com.campus.Main
```

### How to tell if it's actually on

Every time you start the app (either way), the terminal prints a clear banner:
```
 Email notifications: ON  — real emails WILL be sent to students'
                            Gmail addresses when a complaint is resolved.
```
or `OFF` if nothing's configured yet. Check this before assuming email is working.

### All SMTP properties

| Property | Default | Notes |
|---|---|---|
| `smtp.host` | *(empty = disabled)* | Setting this is what turns email on |
| `smtp.port` | `587` | `465` = implicit SSL, `587`/`25` = STARTTLS |
| `smtp.username` | *(empty = no auth)* | Leave unset only for open relays/local testing |
| `smtp.password` | *(empty)* | |
| `smtp.from` | same as `smtp.username` | The "From" address |
| `smtp.fromName` | `Campus Maintenance Desk` | Display name on the From header |
| `smtp.starttls` | `true` unless port is 465 | Force on/off if needed |
| `smtp.ssl` | `true` only if port is 465 | Implicit TLS from the first byte |
| `app.url` | `http://localhost:8080` | The link included in the resolution email — set this to your real deployed URL if it's not running on localhost |

### Provider examples

**Gmail** — `smtp.gmail.com`, port `587`. You can't use your normal password;
generate a 16-character [App Password](https://myaccount.google.com/apppasswords)
(requires 2-Step Verification to be turned on) and use that as `smtp.password`.

**Outlook / Office 365** — `smtp.office365.com`, port `587`, your normal
account credentials (or an app password if MFA is on).

**SendGrid** — `smtp.sendgrid.net`, port `587`, username is literally
`apikey`, password is your SendGrid API key.

**Mailtrap** (fake inbox, great for testing without spamming real students)
— host/port/credentials from your Mailtrap inbox's SMTP settings tab.

### How it works / limits

- Sending happens on a background thread (`EmailService`), so a slow or
  unreachable mail server never delays the staff member's "Save Update"
  click — it fails silently in the server log, not in the UI.
- Uses the standard JavaMail library (bundled as `lib/javax.mail.jar` +
  `lib/javax.activation.jar`) rather than a hand-rolled SMTP client, so
  STARTTLS/SSL/AUTH LOGIN all follow the well-tested standard implementation.
- Only wired up for the "complaint resolved / cannot resolve" event right
  now, matching the in-app notification. Extending it to other events (e.g.
  "your complaint was assigned to staff") is a couple of lines in
  `ComplaintHandler` next to the existing `EmailService.sendAsync(...)` call.
- There's no email queue/retry — if the mail server rejects the message,
  it's logged and dropped rather than retried later.

---

## SMS notifications

Unlike email, there's no free universal protocol for SMS — it requires a
paid gateway account. This app supports **two providers** — pick one with
`sms.provider`:

- **`fast2sms`** (recommended if most of your students have Indian phone
  numbers) — its "q" (Quick SMS) route is built for exactly this kind of
  testing/development use and does **not** require DLT registration.
- **`twilio`** (default, works globally) — but its free trial can only text
  phone numbers you've manually verified, **and** India separately requires
  DLT (Distributed Ledger Technology) registration under TRAI regulations
  for a message to actually reach an Indian handset. Without it, Indian
  carriers (Jio/Airtel/Vi/BSNL) silently block the message *after* Twilio's
  API has already accepted it — so your terminal can show `[sms] sent` while
  nothing ever arrives on the phone. This is a regulatory restriction, not a
  bug in this app.

By default SMS is off — nothing breaks if you skip this section. Easiest way
to enable it: add the `sms.*` lines to the same **`config.properties`** file
described above (there are commented-out examples already in
`config.properties.example` — just uncomment your chosen provider's block
and fill it in).

### Option A — Fast2SMS (recommended for India)

1. Sign up free at [fast2sms.com](https://www.fast2sms.com).
2. Go to **Dev API** in the dashboard and copy your **API Key**.
3. Add to `config.properties`:
   ```
   sms.provider=fast2sms
   sms.fast2sms.apiKey=yourfast2smsapikey
   ```
4. Restart the app. The startup banner should say `SMS notifications: ON`.
5. Resolve a test complaint and check your phone — Fast2SMS's "q" route
   generally delivers to Indian numbers without any extra registration.

### Option B — Twilio

1. Sign up at [twilio.com/try-twilio](https://www.twilio.com/try-twilio) (free trial includes credit).
2. Your **Account SID** and **Auth Token** are on the [Twilio Console](https://console.twilio.com/) dashboard.
3. Buy/activate a **Twilio phone number** (trial accounts get one free) — that's your `sms.fromNumber`.
4. Add to `config.properties`:
   ```
   sms.provider=twilio
   sms.accountSid=ACxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
   sms.authToken=your_auth_token
   sms.fromNumber=+15005550006
   ```
5. **Trial account limitation:** you can only send to phone numbers you've
   manually verified in the Twilio Console (Phone Numbers → Verified Caller
   IDs) — otherwise you'll see error **21608** in the terminal.
6. **Sending to India specifically:** even with a verified number, check
   [Twilio Console → Monitor → Logs → Messaging](https://console.twilio.com/us1/monitor/logs/sms)
   for the message's real delivery status. If it says "undelivered"/"failed"
   despite your terminal showing `[sms] sent`, that's DLT/carrier blocking,
   not a problem you can fix from this app's side — switch to Option A instead.

### All SMS properties

| Property | Default | Notes |
|---|---|---|
| `sms.provider` | `twilio` | `fast2sms` or `twilio` |
| `sms.fast2sms.apiKey` | *(empty)* | From the Fast2SMS dashboard's Dev API page |
| `sms.fast2sms.route` | `q` | Fast2SMS's Quick SMS route — no DLT needed |
| `sms.accountSid` | *(empty = disabled)* | Twilio only — from the Twilio Console |
| `sms.authToken` | *(empty)* | Twilio only — from the Twilio Console, keep secret |
| `sms.fromNumber` | *(empty)* | Twilio only — your Twilio number, E.164 format e.g. `+15005550006` |
| `sms.defaultCountryCode` | `+91` | Prepended to student phone numbers that don't start with `+` (Twilio path) |
| `sms.apiBaseUrl` | `https://api.twilio.com` | Twilio only — for testing against a mock server |
| `sms.fast2sms.apiBaseUrl` | `https://www.fast2sms.com` | Fast2SMS only — for testing against a mock server |

### Student phone numbers

Phone is now a **required field at student registration** (`register.html`)
— validated on the backend too, so it can't be skipped by calling the API
directly. For Twilio, numbers are normalized to E.164 (e.g. `98765 43210` →
`+919876543210`, using `sms.defaultCountryCode`). For Fast2SMS, numbers are
instead reduced to a plain 10-digit local number (e.g. `+91 98765 43210` →
`9876543210`), since that's the format its API expects — the opposite of
Twilio's. Students can update their number later from **My Profile**.

### How it works / limits

- Fires alongside the in-app notification and email, independently — if SMS
  isn't configured (or fails), the other two still work.
- Sending happens on a background thread (`SmsService`), same pattern as
  email — never blocks the staff member's request.
- I verified the actual HTTP request format for both providers (auth header,
  form-encoded body, correct endpoint path, phone number formatting) against
  mock servers that mimic each provider's real API shape, since this
  environment can't reach either provider's real servers to test an
  end-to-end send. Both match their documented APIs exactly, but you should
  send yourself a real test text after setting up credentials to confirm
  your specific account/number are working.
- To switch to a different provider entirely (e.g. MSG91), the whole
  integration is two methods in `SmsService.java` — `sendViaTwilio()` and
  `sendViaFast2Sms()` — copy the pattern of either one, swap the URL, auth
  header, and form fields for your provider's API, and nothing else in the
  app needs to change.

---

## Project structure


├── database/schema.sql        MySQL schema + app DB user
├── config.properties.example  Copy to config.properties for real email/SMS (git-ignored)
├── lib/                       Bundled jars (JDBC driver, Gson)
├── src/com/campus/
│   ├── Main.java               Starts the HTTP server, registers routes
│   ├── db/                     DB connection + first-run demo data seeding
│   ├── model/                  User, Complaint (plain data classes)
│   ├── dao/                    All SQL lives here (UserDAO, ComplaintDAO, NotificationDAO, AnnouncementDAO)
│   ├── util/                   Password hashing, sessions, HTTP helpers, EmailService (SMTP), SmsService (Twilio), PhoneUtil, ConfigLoader
│   └── handlers/                One class per REST endpoint group
├── web/                        Frontend (plain HTML/CSS/JS, no build step)
│   ├── index.html              Login
│   ├── register.html           Student self-registration
│   ├── student.html / staff.html / admin.html
│   ├── css/style.css
│   └── js/                     One file per page + shared api.js
└── uploads/                    Complaint photos land here at runtime
```

## Features implemented

**Student** — register/login (phone required), submit complaint (category,
location, priority, photo), view & filter own complaints, cancel while
pending, timeline of status changes, leave a rating once resolved, edit own
profile, **automatic in-app notification + email + SMS text when their
complaint is resolved (or marked cannot-resolve)**.

**Maintenance Staff** — see complaints assigned to them, update status
(Accepted → In Progress → Resolved / Cannot Resolve) with remarks and an
optional after-photo, edit own profile.

**Admin** — dashboard stats (totals, by status, by category, average
resolution time), full complaint list with filters/search, assign/reassign
staff, CSV export, create/block/delete Staff & Student accounts, post campus
announcements.

## Simplifications from the original spec (worth knowing)

- **Password hashing** uses salted, stretched SHA-256 instead of BCrypt, so
  the project needs zero extra dependencies. Swap in a `jbcrypt` jar if you
  need BCrypt specifically.
- **"Forgot password" is still admin-assisted**, not self-service email
  reset. Now that SMTP is wired up (see below), this would be a small
  addition — generate a reset token, email a link, add one endpoint to
  redeem it — just say the word if you want it added.
- **In-app notifications + real email** — when a staff member marks a
  complaint **Resolved** or **Cannot Resolve**, the student who raised it
  automatically gets (a) an in-app notification (bell icon, top-right of the
  student dashboard, polled every 15s) and (b) a real email, if you've
  configured SMTP — see **[Email notifications](#email-notifications-smtp)**
  below. Without SMTP configured, the app just skips the email silently and
  the in-app notification still works, so there's no setup required to try
  the app out.
- **Photo upload** is done by reading the file as base64 in the browser and
  sending it as JSON, rather than a `multipart/form-data` upload — this
  avoids needing a multipart-parsing library while keeping the "attach a
  photo" feature fully working.

## Configuration

Override DB connection or port with Java system properties:

```bash
java -Ddb.url="jdbc:mysql://localhost:3306/campus_maintenance" \
     -Ddb.user=root -Ddb.password=yourpassword \
     -Dserver.port=9090 \
     -cp "build/classes:lib/mariadb-java-client.jar:lib/gson.jar:lib/javax.mail.jar:lib/javax.activation.jar" com.campus.Main
```

## Troubleshooting

- **SMS shows `ON` in the startup banner but the text never arrives on the
  phone** — "ON" only means credentials are configured, not that a text was
  actually delivered. Check the terminal right after resolving a complaint:
  it always prints either `[sms] sent via ...` or `[sms] FAILED via ... —
  HTTP nnn: <details>`. If it says `FAILED` with Twilio error **21608**,
  your trial account needs that number added under Twilio Console → Phone
  Numbers → Verified Caller IDs. If it says `sent` but nothing arrives on an
  Indian number, that's DLT/carrier-level blocking (see "SMS notifications"
  above) — switch `sms.provider` to `fast2sms`, which doesn't hit this wall.
- **`Email notifications: OFF` even after creating config.properties** — look
  at the very first lines the app prints on startup. It always says either
  `[config] Loaded N setting(s) from <path>` or `[config] No config.properties
  found — looked at: <path>`. That `<path>` is the exact, full location the
  app checked — if your file isn't there, that's why. Common causes: the file
  is still named `config.properties.example` (didn't actually rename it),
  Windows silently added `.txt` to the end (`config.properties.txt` — in File
  Explorer, turn on "File name extensions" under the View tab to check), or
  it's sitting in a subfolder instead of the project root (it needs to be a
  sibling of `README.md`, `src`, `web` — not inside any of those).
- **`RSA public key is not available` / `Public Key Retrieval is not allowed`**
  — this is a MySQL 8 default-auth-plugin issue. The default `db.url` already
  includes `allowPublicKeyRetrieval=true&useSSL=false` to handle it, so you
  should only see this if you overrode `db.url` yourself with `-Ddb.url=...`
  and dropped those parameters — add them back to your custom URL.
- **`Access denied for user 'campus_app'@'localhost'`** — the schema script
  didn't finish running. Re-run `mysql -u root -p < database/schema.sql` and
  check for errors partway through the output (in PowerShell, use
  `Get-Content database/schema.sql | mysql -u root -p` instead — see the
  note above about `<` not working in PowerShell).
- **Port 8080 already in use** — run with `-Dserver.port=9090` (see above)
  and open `http://localhost:9090` instead.
- **VS Code doesn't show a Run button** — confirm the Extension Pack for
  Java is installed and reload the window; unmanaged Java folders need a
  moment to index on first open.
