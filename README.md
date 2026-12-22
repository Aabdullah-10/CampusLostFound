# Campus Lost & Found | مفقودات المعهد

A campus-focused lost-and-found platform for reporting, reviewing, and tracking lost/found items through an Android app and a Kotlin Ktor REST API.

## Project Overview

Lost personal belongings are a common issue in university environments. Students often rely on informal channels (word of mouth, group chats, or scattered posts), which makes it difficult to report a found item, prove ownership, or reach the right person quickly.

Campus Lost & Found provides a centralized digital workflow for this process. Students can create an account, sign in, browse published items, submit found-item reports, and track their own submissions. Administrators use a protected admin area to review incoming reports, manage listed items, and record delivery handover details. The Android application communicates with the backend over HTTP/JSON, and the backend persists data in Microsoft SQL Server.

## Problem & Solution

### The Problem

- Lost and found information is often fragmented across unofficial channels.
- Students have limited visibility into reported items and their status.
- Manual handling makes review, approval, and handover tracking inconsistent.

### Our Solution

- A single mobile application for student reporting and item discovery.
- A REST API backend that centralizes authentication, authorization, and business rules.
- An admin review workflow for approving/rejecting reports and managing item records.
- A SQL Server database for structured storage of users, sessions, items, reports, and password-reset tokens.

## Features

The lists below reflect functionality confirmed in the current source code.

### Student Features

- **Registration and login**: Student registration and login via backend auth endpoints; Android login/sign-up screens are implemented.
- **Authenticated sessions**: Token-based sessions are stored locally (Preferences DataStore) and validated by the backend (`/auth/session`, logout support).
- **Browse available lost-and-found items**: Home feed loads published items from the API (supports lost/found/all feed filtering on the API).
- **Search and category filtering**: Home screen provides text search and category-based filtering for the feed.
- **Submit found-item reports**: Authenticated users can submit found-item reports from the app, including item details, location/date/category/custody information, and contact/finder details.
- **Upload item images**: Image upload is implemented for found-item reports (`/api/items/images`, JPEG/PNG, size-limited).
- **Draft and publish flow (found items)**: Found reports can be saved as drafts, updated, and published through dedicated API endpoints.
- **View item details**: Item details screen loads item data from the API.
- **Manage personal submissions**: "My Ads" view loads the current user's published items; draft loading endpoints/repository methods are implemented.
- **Password reset**: Forgot-password and reset-password flows are implemented (API + Android screens + backend reset page/email delivery service).

### Administrator Features

- **Protected admin access and role-based authorization**: Admin routes require a valid bearer session token and an admin user role.
- **Admin dashboard/statistics**: Admin API provides aggregated statistics; Android admin screen consumes stats and admin data.
- **Review submitted reports**: Admin can list and view report details (with filtering/pagination support in API).
- **Approve or reject reports**: Admin review actions are implemented, including rejection reason handling.
- **Manage listed items**: Admin can list items, view/edit item data, and delete items.
- **Edit or delete items**: Implemented via admin item update/delete endpoints and Android admin edit screen.
- **Manage item handover/delivery status**: Admin delivery endpoint records claimant and delivery details for eligible items.

### Planned / Not Fully Confirmed

- **Student "lost item" creation form in Android UI**: The backend feed/detail model supports lost and found item types, but the Android report submission flow implemented in `HomeActivity` is for found-item reporting. A dedicated student lost-item creation flow is not confirmed.
- **End-user report-management UI beyond item/ad views**: Backend report entities and admin report review exist; a dedicated student-facing report management screen is not confirmed.

## Technology Stack

### Android

| Technology | Usage (confirmed) |
|---|---|
| Kotlin | Android application language |
| Android SDK | Android app target (`minSdk 26`, `targetSdk 37`, `compileSdk 37`) |
| XML Layouts | UI layouts/resources |
| ViewBinding | Enabled in Android module |
| ViewModel / StateFlow | Used in splash flow (`SplashViewModel`, `StateFlow`) |
| Preferences DataStore | Session/token/user/role persistence |
| Ktor Client (OkHttp engine) | Android-to-backend HTTP client |
| kotlinx.serialization (JSON) | API payload serialization/deserialization |
| Coil | Image loading |
| Material Components / AndroidX | UI components and AndroidX libraries |

### Backend

| Technology | Usage (confirmed) |
|---|---|
| Kotlin | Backend language |
| Ktor (Netty) | REST API server |
| kotlinx.serialization | JSON request/response serialization |
| REST API (HTTP/JSON) | Client-server communication |
| JDBC (Microsoft SQL Server driver) | Database connectivity |
| HikariCP | JDBC connection pooling |
| BCrypt (`jbcrypt`) | Password hashing/verification |
| Jakarta Mail / Angus Mail | SMTP email delivery for password reset |

### Database

| Technology | Usage (confirmed) |
|---|---|
| Microsoft SQL Server | Primary relational database |
| SQL scripts (`init.sql`, migrations) | Schema initialization/migration scripts |

### Development Tools

| Tool | Notes |
|---|---|
| Gradle (Wrapper) | Build/run for Android and backend modules |
| JDK 21 | Backend toolchain (`kotlin { jvmToolchain(21) }`) |
| Android Studio / IntelliJ IDEA | Recommended IDEs for Android/Kotlin development |
| SQL Server Management Studio (SSMS) | Recommended for running SQL scripts and DB administration |

## System Architecture

The project uses a client-server architecture. The Android app communicates only with the Ktor REST API. The backend handles business logic and database access; the Android app never connects to SQL Server directly.

```mermaid
flowchart LR
    A["Android Application<br/>(Kotlin + XML + ViewBinding)"] -->|"REST API (HTTP/JSON)"| B["Ktor Backend"]
    B --> C["SQL Server Database"]

    subgraph Backend Responsibilities
        B1["Authentication"]
        B2["Authorization / Role Checks"]
        B3["Student APIs"]
        B4["Admin APIs"]
        B5["Business Logic"]
        B6["Database Access (JDBC/HikariCP)"]
    end

    B --- B1
    B --- B2
    B --- B3
    B --- B4
    B --- B5
    B --- B6
```

## Database Design

The database schema is defined in `backend/src/main/resources/db/init.sql` and extended by `backend/src/main/resources/db/migrations/001_admin_role_review.sql`. The backend also performs schema checks/updates at startup (`DatabaseSchema.kt`).

| Table | Responsibility (confirmed) |
|---|---|
| `dbo.Users` | Stores user accounts (name, email, phone number, password hash, role, creation time). Includes unique indexes for email and phone number. |
| `dbo.LostItems` | Stores lost-item records, owner reference, item details, status/review/delivery metadata, and timestamps. |
| `dbo.FoundItems` | Stores found-item records, owner reference, item details (including custody/handover/publication fields), status/review/delivery metadata, and timestamps. |
| `dbo.Reports` | Stores report records linked to a user and optionally to a lost/found item, including report/review status and reviewer metadata. |
| `dbo.AuthSessions` | Stores hashed auth session tokens with expiration/revocation timestamps for authenticated API access. |
| `dbo.PasswordResetTokens` | Stores hashed password-reset tokens with expiration/used/revoked timestamps. |

## Project Structure

```text
CampusLostFound/
├── android-app/                         # Android client (Kotlin, XML, ViewBinding)
│   ├── app/src/main/java/com/campuslostfound/app/
│   │   ├── data/                        # Local session storage + remote API clients/models
│   │   ├── repository/                  # Android repositories (auth/session/items/admin)
│   │   └── ui/                          # Activities/screens (splash, auth, home, details, admin)
│   ├── app/src/main/res/                # Layouts, drawables, strings, themes, network config
│   └── build.gradle.kts                 # Android module config (API_BASE_URL BuildConfig field)
├── backend/                             # Ktor backend (REST API)
│   ├── src/main/kotlin/com/campuslostfound/backend/
│   │   ├── database/                    # DB factory and schema initialization
│   │   ├── models/                      # API/domain DTOs
│   │   ├── plugins/                     # Routing/serialization setup
│   │   ├── repositories/                # SQL data access
│   │   ├── routes/                      # HTTP routes (auth/items/admin/health/reset page)
│   │   └── services/                    # Business logic (auth/session/items/admin/storage/email)
│   ├── src/main/resources/
│   │   ├── application.conf             # Ktor/DB/storage/reset/SMTP configuration
│   │   └── db/                          # init.sql and migrations
│   ├── .env.example                     # Local environment variable template
│   └── build.gradle.kts                 # Backend build config (JVM toolchain 21)
└── README.md
```

### Module Responsibilities

- **`android-app`**: User-facing Android client. Handles UI, local session state, and API calls to the backend.
- **`backend`**: Ktor server exposing REST endpoints, enforcing validation/auth/role checks, applying business rules, and reading/writing SQL Server data.

## Getting Started

The commands below are written for **Windows (PowerShell)** and match the repository's Gradle wrapper setup.

### Prerequisites

- **JDK 21** (required by backend toolchain)
- **Android Studio** or **IntelliJ IDEA** (Android support)
- **Android SDK** (for building/running the Android app)
- **Microsoft SQL Server** (local or reachable instance)
- **SQL Server Management Studio (SSMS)** (recommended)
- **Git**

### Clone the Repository

```powershell
git clone https://github.com/Aabdullah-10/CampusLostFound.git
cd CampusLostFound
```

### Database Setup

1. Ensure SQL Server is running and you have permissions to create databases/tables/indexes.
2. Run the initialization script:
   - `backend/src/main/resources/db/init.sql`
3. (Optional, for existing databases / schema upgrade) Run:
   - `backend/src/main/resources/db/migrations/001_admin_role_review.sql`

Example using `sqlcmd` (adjust server/authentication for your environment):

```powershell
sqlcmd -S localhost -E -i "backend\src\main\resources\db\init.sql"
sqlcmd -S localhost -E -i "backend\src\main\resources\db\migrations\001_admin_role_review.sql"
```

> Use a SQL Server login/user with sufficient permissions for schema creation and updates. The backend also performs schema initialization/checks on startup.

### Backend Configuration

The backend reads configuration from `backend/src/main/resources/application.conf` and supports environment variables. It also attempts to load a local `.env` file (from the working directory or `backend/.env`) for database settings.

1. Copy the example file and edit local values:

```powershell
Copy-Item backend\.env.example backend\.env
```

2. Set values as needed (do not commit secrets):

| Variable | Purpose (from code/config) |
|---|---|
| `DB_HOST` | SQL Server host |
| `DB_PORT` | SQL Server port |
| `DB_NAME` | Database name |
| `DB_USER` | SQL Server username (when integrated security is disabled) |
| `DB_PASSWORD` | SQL Server password (when integrated security is disabled) |
| `DB_INTEGRATED_SECURITY` | Use integrated security (`true`/`false`) |
| `DB_ENCRYPT` | JDBC encryption setting |
| `DB_TRUST_SERVER_CERT` | JDBC trust server certificate setting |
| `APP_RESET_PASSWORD_URL` | Base URL used in password-reset links |
| `RESET_TOKEN_TTL_MINUTES` | Password reset token TTL (minutes) |
| `SMTP_ENABLED` | Enable/disable SMTP email sending |
| `SMTP_HOST` | SMTP host |
| `SMTP_PORT` | SMTP port |
| `SMTP_USERNAME` | SMTP username |
| `SMTP_PASSWORD` | SMTP password |
| `SMTP_FROM_EMAIL` | Sender email address |
| `SMTP_FROM_NAME` | Sender display name |
| `SMTP_STARTTLS` | Enable STARTTLS |
| `SMTP_SSL` | Enable SSL |

Additional supported variables (from `application.conf` / code):

- `PORT` (backend HTTP port; default `8081`)
- `UPLOADS_DIR` (item image upload directory; default `./uploads/items`)

**Important:** Never commit real credentials, SMTP secrets, or production passwords to the repository.

### Run the Backend

From the repository root:

```powershell
cd backend
.\gradlew.bat build
.\gradlew.bat run
```

By default, the backend listens on `http://0.0.0.0:8081` (port `8081`, overridable via `PORT`).

### Run the Android Application

1. Open the `android-app` directory in Android Studio.
2. Let Gradle sync complete.
3. Configure the backend API base URL (see below).
4. Build and run the app on an emulator or physical device.

Build from PowerShell:

```powershell
cd android-app
.\gradlew.bat assembleDebug
```

#### Configure API Base URL (Android)

The Android app reads `API_BASE_URL` from a Gradle property and exposes it as `BuildConfig.API_BASE_URL`.

- **Gradle property name:** `API_BASE_URL`
- **Default value (if not set):** `http://127.0.0.1:8081`
- **Emulator (Android Emulator) typical value:** `http://10.0.2.2:8081` (maps emulator to the host machine)

Run with an emulator-facing URL:

```powershell
cd android-app
.\gradlew.bat installDebug -PAPI_BASE_URL=http://10.0.2.2:8081
```

For a **physical Android device on the same Wi-Fi network**:

- Use your development machine's LAN IP address and backend port, for example:
  - `-PAPI_BASE_URL=http://192.168.1.10:8081`
- Ensure the backend is running and reachable from the device (same network, firewall/port allowed).

> The Android network security config allows cleartext traffic for local development hosts (including localhost/10.0.2.2 and local IP ranges). Do not use cleartext HTTP for production deployments.

## API Overview

Main API groups are defined under backend routes. Endpoints below are verified from source code.

### Health

| Method | Path | Description |
|---|---|---|
| `GET` | `/health` | Basic service health/status response |

### Authentication

| Method | Path | Description |
|---|---|---|
| `POST` | `/auth/register` | Register a new user and return an auth session/token |
| `POST` | `/auth/login` | Login and return an auth session/token |
| `POST` | `/auth/forgot-password` | Start password reset flow (email delivery when configured) |
| `POST` | `/auth/reset-password` | Reset password using a reset token |
| `GET` | `/auth/session` | Validate current bearer token/session |
| `POST` | `/auth/logout` | Revoke current bearer token/session |

### Items (Student/Public + Authenticated Item Operations)

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/items` | List/feed items (supports filters such as `type`, `query`, `location`, `category`, `owner`, `publicationStatus`) |
| `GET` | `/api/items/my-drafts` | List current user's draft found items (auth required) |
| `POST` | `/api/items` | Create found item (auth required; found-item request) |
| `POST` | `/api/items/found` | Create found item (auth required) |
| `PUT` | `/api/items/found/{id}` | Update found draft item (auth required, owner only) |
| `POST` | `/api/items/found/{id}/publish` | Publish found draft item (auth required, owner only) |
| `POST` | `/api/items/images` | Upload item image (auth required, JPEG/PNG) |
| `GET` | `/api/items/{key}` | Get item details by key (published public; draft restricted to owner) |
| `GET` | `/uploads/items/{file}` | Serve uploaded item image file |

### Admin (Protected, Admin Role Required)

| Method | Path | Description |
|---|---|---|
| `GET` | `/admin/stats` | Dashboard statistics |
| `GET` | `/admin/reports` | List reports (filters/pagination) |
| `GET` | `/admin/reports/{id}` | Get report details |
| `POST` | `/admin/reports/{id}/approve` | Approve report |
| `POST` | `/admin/reports/{id}/reject` | Reject report (reason required) |
| `GET` | `/admin/items` | List items (filters/pagination) |
| `POST` | `/admin/items/{key}/deliver` | Mark eligible item as delivered / record handover |
| `PUT` | `/admin/items/{key}` | Update item |
| `DELETE` | `/admin/items/{key}` | Delete item |
| `GET` | `/admin/lookups` | Lookup values for admin UI |

### Password Reset Page

| Method | Path | Description |
|---|---|---|
| `GET` | `/reset-password` | Browser reset-password page (uses token query parameter and calls reset API) |

## Security

### Implemented (Verified)

- **Password hashing**: Passwords are hashed with BCrypt before storage; login/reset flows verify/update hashed passwords.
- **Token-based authentication**: Backend issues session tokens and stores only token hashes in the database (`AuthSessions`).
- **Session expiration and revocation**: Session tokens have expiration checks; logout revokes the current token and password reset revokes user sessions.
- **Role-based access control**: Admin routes verify both a valid session token and an admin role before allowing access.
- **Protected admin endpoints**: Admin APIs return unauthorized/forbidden responses when auth/role checks fail.
- **Environment-based configuration**: Database/SMTP/reset settings are configurable via environment variables and `application.conf`.
- **Basic request validation**: Backend validates registration/login/reset/item/admin payloads and returns structured API error responses.
- **Upload constraints**: Image uploads are limited to JPEG/PNG and a maximum file size.

### Production Recommendations (Not Claimed as Implemented)

- Use HTTPS/TLS for all client-server communication.
- Use strong secrets/credentials management and rotate credentials regularly.
- Restrict CORS/origins, rate limiting, and monitoring according to deployment needs.
- Harden SMTP/reset configuration and validate production domain settings.
- Review database permissions using least-privilege principles.

## Future Improvements

- Add a dedicated student flow for creating and managing lost-item reports (if product requirements expand beyond current found-item submission flow).
- Add automated tests for Android UI flows and more backend integration scenarios.
- Add CI checks for build/test/security scanning.
- Add pagination/infinite scrolling UX improvements in the mobile feed where appropriate.
- Add production deployment documentation (reverse proxy, TLS, environment hardening).

## License

No license file is currently specified in this repository. Add a `LICENSE` file if you intend to define usage and distribution terms.
