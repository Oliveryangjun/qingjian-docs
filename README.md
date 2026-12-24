# Qingjian

**English** | [简体中文](README.zh-CN.md)

**A lightweight, self-hosted collaborative documentation platform.** The frontend and backend are packaged as **a single Java process plus a single PostgreSQL database**, with no dependency on external services, CDNs, or object storage. It is designed for teams that want to keep product docs, technical designs, meeting notes, and knowledge bases on an intranet or private server.

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3-42b883.svg)](https://vuejs.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-14%2B-336791.svg)](https://www.postgresql.org/)

> Qingjian is a lightweight, self-hosted team documentation platform for teams that want to keep their knowledge base inside their own intranet. One Java process + one PostgreSQL database, no external dependencies.

## Features

- **Teams and permissions**: System administrators manage accounts. Each space has three roles — Owner (`OWNER`), Editor (`EDITOR`), and Viewer (`VIEWER`) — enforced at every layer.
- **Spaces, folders, and document tree**: Switch between multiple spaces; create folders and nested subfolders; organize documents and child documents inside folders; drag and drop to change hierarchy and order.
- **WYSIWYG online editing**: Edit document content directly like a typical online document, with headings, bold, italic, strikethrough, quotes, lists, links, tables, code blocks, and image/file insertion. Changes are auto-saved after typing stops, with optimistic locking on version numbers and conflict handling (reload or overwrite).
- **Import and export**: Import Markdown (`.md` / `.markdown`), Word (`.doc` / `.docx`), and Excel (`.xls` / `.xlsx`) files and convert them into editable online documents. Any document can be exported as Markdown with one click (attachments are bundled into a zip). All documents are also automatically mirrored to a local export directory by space and folder hierarchy for easy browsing and backup.
- **Document outline**: The left-hand **Outline** panel extracts headings from the document body. Click a heading to jump to that section; the outline updates live while editing.
- **Version history**: Every create, edit, and rollback creates an immutable snapshot. Supports line-level diff, viewing historical content, one-click rollback, and bulk cleanup of old versions.
- **Comments and attachments**: Select text in the document to comment on that exact snippet. Comments highlight the referenced content and show author, timestamp, and quoted text. Also supports document-level comments, image/file upload and insertion, authenticated attachment downloads, and per-file size and extension whitelist controls.
- **Global search**: Fuzzy search across titles and body content, with title matches prioritized and results isolated by space permissions. Press `Ctrl + K` to open search from anywhere.
- **User and permission management**: Administrators can create sub-accounts, assign system roles (regular user or system administrator), and grant access to specific spaces as Editor or Viewer either at creation time or later. Accounts can also be enabled/disabled and passwords reset. Self-registration is disabled.

## Tech Stack

- Backend: Java 17, Spring Boot 3.3, MyBatis-Plus 3.5, Spring Security Crypto (BCrypt), jjwt, PostgreSQL JDBC
- Database: PostgreSQL 14+ (16 recommended)
- Frontend: Vue 3, Vite 6, Pinia, Vue Router, Element Plus, marked, DOMPurify, Turndown, diff
- Deployment: Single jar serving frontend static assets; includes Dockerfile and docker-compose.yml

## Quick Start (Docker Compose)

Requires Docker and Docker Compose v2.

```bash
cp .env.example .env
# Edit .env: at minimum, change DB_PASSWORD, JWT_SECRET, and ADMIN_PASSWORD
docker compose up -d --build
```

Once started, open `http://<server-ip>:8899`.

On first startup, when the user table is empty, an administrator account is created automatically. If there are no spaces yet, a sample space named "欢迎使用青简" (Welcome to Qingjian) is also created:

- Default username: `admin`
- Default password: `admin123456` (configured by `ADMIN_PASSWORD` in `.env`; change it in **User Management** after logging in)
- Changing `ADMIN_PASSWORD` later does not overwrite an existing administrator account

Common operations:

```bash
docker compose ps                  # Show containers and health status
docker compose logs -f app         # Follow application logs
docker compose restart app         # Restart the application
docker compose down                # Stop and remove containers (keep data volumes)
docker compose down -v             # Stop and remove containers and volumes (deletes data; use with care)
```

Data is persisted in three named volumes: `pgdata` for PostgreSQL data, `uploads` for attachment files, and `exports` for the Markdown mirror export directory. To upgrade, run `docker compose up -d --build`; the database schema is initialized idempotently from `schema.sql` on startup.

If builds are slow due to network conditions, configure and uncomment these values in `.env`:

- `NPM_REGISTRY=https://registry.npmmirror.com`
- `MAVEN_MIRROR_URL=https://maven.aliyun.com/repository/public`

## Usage

1. Open `http://<server-ip>:8899` in a browser and log in with the administrator account created on first startup. Use the avatar menu in the bottom-left corner to open **User Management**, reset the administrator password, and add sub-accounts.
2. Create a space from the home page or the left sidebar, then open it. Use the left panel to create folders and documents and drag items to adjust hierarchy and order.
3. Open a document and edit directly; changes auto-save when you stop typing. Use **Outline** on the left to jump between sections, and the top-right menu to view version history or export Markdown (attachments are bundled as a zip). Select text or open the comments panel to add comments. Use the attachments panel to upload images/files and insert them into the document.
4. Press `Ctrl + K` on any page to search documents you have access to. Administrators can assign spaces and roles (`OWNER` / `EDITOR` / `VIEWER`) in **User Management**.
5. See **API Conventions** below for API details, and [SECURITY.md](SECURITY.md) for deployment and security recommendations.

## Local Development

Requirements: JDK 17, Node.js 18+, PostgreSQL 14+, Maven 3.9+.

### Prepare PostgreSQL

Run as a local PostgreSQL superuser:

```sql
CREATE USER qingjian WITH PASSWORD 'qingjian_pass';
CREATE DATABASE qingjian OWNER qingjian;
```

Default connection settings: `localhost:5432`, database `qingjian`, user `qingjian`, password `qingjian_pass`. On startup the application executes `backend/src/main/resources/schema.sql` (all statements use `IF NOT EXISTS` and are safe to run repeatedly).

### Start the Backend

```bash
cd backend
mvn -DskipTests package
java -jar target/qingjian.jar
```

The backend listens on `http://localhost:8899` by default. Override configuration with environment variables, for example:

```bash
DB_HOST=localhost DB_PORT=5432 DB_NAME=qingjian DB_USERNAME=qingjian DB_PASSWORD=qingjian_pass \
JWT_SECRET=<replace-with-at-least-32-random-bytes> \
java -jar target/qingjian.jar
```

### Start the Frontend Dev Server

```bash
cd frontend
npm install
npm run dev -- --host 127.0.0.1
```

Open `http://127.0.0.1:5173`. Vite is configured to proxy `/api` requests to `http://localhost:8899`.

### Build a Single Executable Jar (Production)

```bash
cd frontend
npm run build
# Copy the build output into the backend static resources directory.
# Windows PowerShell:
#   Remove-Item -Recurse -Force ..\backend\src\main\resources\static -ErrorAction SilentlyContinue
#   Copy-Item -Recurse dist ..\backend\src\main\resources\static
# Linux / macOS:
#   rm -rf ../backend/src/main/resources/static && cp -r dist ../backend/src/main/resources/static

cd ../backend
mvn -DskipTests package
java -jar target/qingjian.jar
```

Then `http://localhost:8899` serves both the frontend and backend APIs. Refreshing any frontend route (for example `/app/spaces/1`) falls back to `index.html` instead of returning 404. The Docker build performs this merge automatically.

## Environment Variables

- `APP_PORT`: Docker host port mapping, default `8899`
- `SERVER_PORT`: Backend listen port, default `8899`
- `DB_HOST`: PostgreSQL host, default `localhost` (`db` in Docker Compose)
- `DB_PORT`: PostgreSQL port, default `5432`
- `DB_NAME`: Database name, default `qingjian`
- `DB_USERNAME`: Database user, default `qingjian`
- `DB_PASSWORD`: Database password, default `qingjian_pass`
- `JWT_SECRET`: JWT signing secret, **at least 32 bytes**; must be replaced in production
- `JWT_EXPIRE_DAYS`: Login session lifetime in days, default `7`
- `COOKIE_SECURE`: Whether the login cookie is sent over HTTPS only, default `false`; recommended to set `true` after enabling HTTPS
- `STORAGE_DIR`: Attachment storage directory, default `./data/uploads`
- `DOC_EXPORT_DIR`: Local Markdown mirror export directory. When running the jar directly, defaults to `../文档` (relative to the `backend` working directory, i.e. the `文档` folder under the project root); in Docker Compose it is fixed to `/app/data/export` (the `exports` named volume)
- `MAX_FILE_SIZE`: Maximum attachment size in bytes, default `10485760` (10 MB)
- `ADMIN_USERNAME` / `ADMIN_PASSWORD` / `ADMIN_DISPLAY_NAME`: Used when initializing the first administrator
- `JAVA_OPTS`: JVM options inside the Docker container, default `-Xms256m -Xmx512m`

## Permission Model

System roles:

- `ADMIN`: Manage all users and access all spaces (treated as owner within any space)
- `USER`: Regular member; can only access spaces explicitly granted to them

Space roles:

- `OWNER`: View, create/edit/move/delete documents and folders, upload/delete attachments, post/delete comments, manage space members and settings, delete the space; each space has exactly one owner
- `EDITOR`: View, create/edit/move/delete documents and folders, upload/delete attachments, post comments; cannot manage members or delete the space
- `VIEWER`: Read-only; can view documents and version history, view comments, download attachments; cannot edit, comment, upload, or delete

In the backend, permission checks go through `SpaceAccessService.requireMember / requireEditor / requireOwner`; the frontend only uses permissions to decide which actions to expose.

## API Conventions

- All endpoints return `{"code":200,"message":"ok","data":...}`. Errors return a non-2xx HTTP status with the same response shape; `data` may include conflict details.
- Login state is stored in an HttpOnly cookie named `QINGJIAN_TOKEN` (JWT, SameSite=Lax, 7 days by default), and the `Authorization: Bearer <token>` header is also supported.
- All `/api/**` endpoints require authentication except `/api/auth/login`, `/api/auth/me`, and `/api/health`. Every request checks the database to confirm the account is still enabled; disabling an account invalidates existing sessions immediately.
- Common status codes: `400` validation or business rule failure, `401` not logged in or session expired, `403` forbidden, `404` resource not found, `409` uniqueness conflict or document version conflict, `500` server error.
- Document saves include `version` for optimistic locking. On conflict the API returns `409` with `currentVersion`, `updatedByName`, and `updatedAt` in `data`; the frontend then asks the user to reload or overwrite.

### API Reference

Authentication:

- `POST /api/auth/login`: Log in with username and password; sets the login cookie
- `POST /api/auth/logout`: Log out and clear the cookie
- `GET /api/auth/me`: Return the current user; returns `data: null` (not an error) when not logged in

Health check:

- `GET /api/health`: Service health status

Administrator user management (`ADMIN` required):

- `GET /api/admin/users`: List users, including assigned spaces and roles
- `POST /api/admin/users`: Create a sub-account; pass `permissions: [{spaceId, role}]` in the request body to assign space permissions immediately
- `PUT /api/admin/users/{id}/status`: Enable/disable a user
- `PUT /api/admin/users/{id}/password`: Reset a user's password
- `PUT /api/admin/users/{id}/permissions`: Update system role and space permissions (when `systemRole` is `USER`, `permissions` replaces space roles; existing space owner permissions are preserved and cannot be changed here; the current account's system role cannot be changed)

Spaces and members:

- `GET /api/spaces`: List spaces visible to the current user
- `POST /api/spaces`: Create a space
- `GET /api/spaces/{id}`: Space details
- `PUT /api/spaces/{id}`: Update a space (`OWNER`)
- `DELETE /api/spaces/{id}`: Delete a space (`OWNER`)
- `GET /api/spaces/{id}/members`: List members
- `POST /api/spaces/{id}/members`: Add a member by username (`OWNER`)
- `PUT /api/spaces/{id}/members/{memberId}`: Change a member's role (`OWNER`)
- `DELETE /api/spaces/{id}/members/{memberId}`: Remove a member (`OWNER`)

Document tree and documents:

- `GET /api/spaces/{spaceId}/docs`: Document tree for a space (nodes include `folder: true/false`)
- `POST /api/spaces/{spaceId}/docs`: Create a document or folder; optional `parentId` places it under a parent, `folder: true` creates a folder, and `title` sets the name
- `POST /api/spaces/{spaceId}/docs/import`: Import a file as a document (`multipart/form-data`, field `file` supports `.md/.markdown/.doc/.docx/.xls/.xlsx`; optional `parentId` targets a folder; Editor or above only)
- `GET /api/docs/{id}`: Document details (breadcrumbs, permission flags, comment and attachment counts)
- `GET /api/docs/{id}/export`: Export a single document (`.md` when there are no attachments, `.zip` when attachments exist)
- `PUT /api/docs/{id}`: Save a document (title, content, `version` optimistic lock); also used to rename folder nodes
- `PUT /api/docs/{id}/move`: Move a document/folder or reorder siblings (`parentId`, `beforeId`, `afterId`)
- `DELETE /api/docs/{id}`: Delete a document/folder and its subtree (soft delete, also cleans up comments and attachments)

Version history:

- `GET /api/docs/{id}/versions`: List versions
- `GET /api/docs/{id}/versions/{versionNo}`: Get a specific version
- `DELETE /api/docs/{id}/versions`: Bulk delete historical versions (body `{"versionNos":[2,3]}`; the current version cannot be deleted)
- `POST /api/docs/{id}/versions/{versionNo}/rollback`: Roll back to a version (creates a new `ROLLBACK` version record)

Comments:

- `GET /api/docs/{docId}/comments`: List comments
- `POST /api/docs/{docId}/comments`: Post a comment (optional `quoteText` for selected text, up to 500 characters)
- `DELETE /api/comments/{id}`: Delete a comment (comment author, space owner, or system administrator)

Attachments:

- `GET /api/docs/{docId}/attachments`: List attachments
- `POST /api/docs/{docId}/attachments`: Upload an attachment (`multipart/form-data`, field name `file`)
- `GET /api/attachments/{id}/content`: Read/preview an attachment inline (requires login and space permission)
- `GET /api/attachments/{id}/download`: Download an attachment (requires login and space permission)
- `DELETE /api/attachments/{id}`: Delete an attachment (soft delete and remove the physical file)

Search:

- `GET /api/search?searchText=<keyword>&spaceId=<optional-space-id>`: Fuzzy search across titles and content; results only include documents the current user can access

## Project Structure

```text
.
├── backend/                     # Spring Boot 3 backend
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/qingjian/
│       │   ├── auth/            # Login, JWT, current user
│       │   ├── user/            # System users and admin APIs
│       │   ├── space/           # Spaces, members, centralized permission checks
│       │   ├── doc/             # Document tree, online editing, import/export, versions, search
│       │   ├── comment/         # Document comments
│       │   ├── attachment/      # Attachment upload, authenticated reads, storage
│       │   ├── bootstrap/       # First-run admin and sample space setup
│       │   ├── config/          # Basic configuration
│       │   └── common/          # Unified responses, exceptions, interceptors, config
│       └── resources/
│           ├── application.yml
│           └── schema.sql       # PostgreSQL schema (idempotent)
├── frontend/                    # Vue 3 + Vite frontend
│   ├── src/
│   │   ├── api/                 # Axios instance and API wrappers
│   │   ├── components/          # Sidebar, document tree, search, comments, attachments, versions, editor, etc.
│   │   ├── stores/              # Pinia: auth state, workspace
│   │   ├── utils/               # Markdown, outline extraction, comment highlighting, etc.
│   │   ├── views/               # Login, space overview, document editor, user management
│   │   └── styles/              # Global styles and document typography
│   └── package.json
├── scripts/smoke-test.ps1       # Backend API smoke test script (PowerShell 7+)
├── .github/                     # GitHub Issue / PR templates and Actions CI
├── .gitee/                      # Gitee Chinese Issue / PR templates
├── CODE_OF_CONDUCT.md           # Code of Conduct (Contributor Covenant 2.1)
├── CONTRIBUTING.md              # Contributing guide
├── SECURITY.md                  # Security policy and vulnerability reporting
├── CHANGELOG.md                 # Changelog
├── RELEASE.md                   # GitHub / Gitee release and compliance notes
├── Dockerfile                   # Multi-stage frontend + backend build producing a single image
├── docker-compose.yml           # app + PostgreSQL orchestration with health checks
├── .env.example                 # Example environment variables
├── LICENSE                      # Apache License 2.0
├── NOTICE                       # Trademark and copyright notices
├── README.md                    # English documentation
└── README.zh-CN.md              # Chinese documentation
```

At runtime the application creates directories such as `文档/` (Markdown mirror export directory) and `backend/data/uploads/` (attachments). They are ignored by `.gitignore`; do not commit them.

## Data and Security Notes

- All data (users, documents, versions, comments, attachments) stays in your own PostgreSQL and local disk volumes. Frontend assets are bundled into the jar; no external CDNs, fonts, or analytics services are contacted, so the platform can run on an isolated intranet.
- Passwords are stored with BCrypt. Login sessions use JWT in an HttpOnly cookie, which frontend scripts cannot read.
- Uploaded attachments are renamed to UUIDs on disk; original filenames are kept only for display/download. Extensions are whitelisted and file size is limited. Attachment read endpoints require login and space membership and never expose physical paths.
- For public deployments, change the default administrator password, `DB_PASSWORD`, and `JWT_SECRET`, terminate HTTPS at a reverse proxy such as Nginx, and set `COOKIE_SECURE=true`.
- The service itself does not terminate TLS. If exposed to the public internet, place it behind a reverse proxy or secure tunnel.
- Backup: dump the database with `docker compose exec db pg_dump -U qingjian qingjian > backup.sql` and back up the `uploads` volume (or host mount directory). To restore, import the SQL and restore the attachment directory.

## API Smoke Test

The repository includes a PowerShell 7+ script that uses a running service to create temporary spaces and users and verify health checks, login, permission boundaries, optimistic locking, version rollback and cleanup, document export, attachment download, search isolation, user disabling and password reset, and document/space deletion (55 assertions in total):

```powershell
pwsh ./scripts/smoke-test.ps1 -BaseUrl http://localhost:8899
```

The script logs in with `admin / admin123456` by default. If your administrator password differs, update it in the script first. Temporary `smoke_*` users created by the script remain in the user table; disable or ignore them in **User Management**.

## FAQ

- **Port already in use**: Change `APP_PORT` in `.env`, or pass `--server.port=8081` when running locally.
- **Database connection failed**: Confirm PostgreSQL is running, database `qingjian` and user `qingjian` exist, and `DB_HOST / DB_PORT / DB_NAME / DB_USERNAME / DB_PASSWORD` match. Under Docker Compose, `app` waits for the `db` health check before starting.
- **Upload says file is too large**: Increase `MAX_FILE_SIZE` and relax request body limits on your reverse proxy if applicable.
- **Forgot administrator password**: If another administrator account exists, reset it from **User Management**. If no administrator can log in, recover through the database or reinitialize the data volume (this deletes data; back up first).
- **Chinese output looks garbled in Windows console**: This is a terminal encoding issue and does not affect the API or web UI. Run `chcp 65001` in PowerShell first.

## Community and Commercial Editions

This repository is the **Community Edition**, licensed under Apache License 2.0. It includes all core collaboration features described above and is free to use for personal and commercial purposes. Self-hosting, modifications, and contributions are welcome.

Enhanced capabilities for organizations are maintained separately as a **Commercial Edition** (private repository, not included here). Planned capabilities include enterprise login and SSO (OIDC / LDAP / Feishu / DingTalk / WeCom), fine-grained document and folder permissions, external share links and watermarks, audit logs, object storage (S3 / MinIO), online preview for Office / PDF files, version retention and cleanup policies, backup and restore, multi-organization and multi-tenancy, high-availability deployment, and dedicated technical support.

This repository contains Community Edition functionality only. It does not include self-registration, SSO, audit logs, external share links, document-level permissions, object storage, online Office preview, multi-tenancy, or other Commercial Edition capabilities. The Community Edition will not charge indirectly by limiting users, spaces, or documents.

The Commercial Edition is maintained independently and its code is not in this repository. For commercial licensing or custom support, contact the maintainer through the contact details published on the repository homepage. The Community Edition's feature scope and contribution channels remain unaffected.

## Availability and Mirrors

This project is published on both GitHub and Gitee with the same code and version tags. Issues and Pull Requests are accepted on either platform. Gitee users can follow the Docker Compose or local development instructions in this document directly; no GitHub-only resources are required. Users in mainland China can speed up builds with the npm / Maven mirror settings in `.env`.

Repository settings, release steps, and pre-release compliance checks for both platforms are documented in [RELEASE.md](RELEASE.md).

## Contributing

Issues and Pull Requests are welcome. Before contributing, read [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md). Report security issues privately as described in [SECURITY.md](SECURITY.md); do not open a public issue. Maintainers should follow [RELEASE.md](RELEASE.md) to keep GitHub and Gitee releases in sync.

## License

This project is licensed under the [Apache License 2.0](LICENSE).

The names and marks "青简" and "Qingjian" are not licensed under the open-source license. See [NOTICE](NOTICE) for details.