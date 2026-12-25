# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

Personal blog (月下雪) with multiple accounts and an MCP server for AI clients. Two independent projects in one repo:

- `server/` — Spring Boot 4 (Java 21), MyBatis, MySQL, Flyway, Spring AI (MCP server), JWT (`com.auth0:java-jwt`), Lombok. Package root `moon.yukiss`.
- `web/` — Vue 3 (`<script setup>`), Vite, Vue Router, Reka UI, Axios, markdown-it + DOMPurify.

Project docs are in Chinese: `README.md` (overview, quick start), `docs/API.md` (authoritative HTTP API reference — keep it in sync when changing endpoints or response shapes), `docs/DEVELOPMENT.md` (config table, architecture, conventions, build/release), `docs/MCP.md` (AI access). Update `docs/DEVELOPMENT.md` too when changing config keys or architecture. UI strings and error messages are in Chinese.

Style: a plain modern blog; anime art only appears in pictures the owner uploads (admin → 外观). No mascot, ribbons or joke names in the UI.

## Commands

`start.bat` launches both (backend on :4000 via `mvn clean spring-boot:run`, frontend on 127.0.0.1:3000 via `npm run dev`). There is no `mvnw` script; use a system `mvn`.

Backend (run in `server/`):

```bash
mvn spring-boot:run
mvn test
mvn test -Dtest=ArticleServiceImplTest
mvn test -Dtest=ArticleServiceImplTest#methodName
```

Frontend (run in `web/`):

```bash
npm run dev
npm test
npx vitest run src/utils/markdown.test.js
npm run lint          # ESLint (eslint.config.js)
npm run format        # Prettier write; format:check only checks
npm run build
npm run test:e2e      # Playwright; needs both builds and E2E_DB_URL (see docs/DEVELOPMENT.md)
```

Vitest is configured inside `vite.config.js` (jsdom, globals); on Node 25+ run it with `NODE_OPTIONS=--no-experimental-webstorage`. Tests live next to the source as `*.test.js`. The backend has no linter. `integration/*Test` run only when `BLOG_TEST_DB_URL` is set and **truncate every table** in that database. CI (`.github/workflows/ci.yml`) is manual only (`workflow_dispatch`), so run the tests locally before committing; it runs all of these plus shellcheck and a real-Nginx check of the site config — keep `npm run lint` and `npm run format:check` clean.

Deployment (see `docs/DEPLOYMENT.md`): `bash deploy/deploy.sh` builds both projects and installs them on the server reachable as SSH alias `Acana` (Tencent Cloud Lighthouse, Ubuntu 24.04), served at https://blog.yukixs.space. The server is shared with other services, so the Nginx site must stay bound to that `server_name` (never `default_server`). Nginx serves `web/dist` and proxies `/api/` → `127.0.0.1:4000` (prefix stripped), so production builds use `VITE_API_BASE_URL=/api` from `web/.env.production`. `/articles/{id}` goes to the backend's `/pages/articles/{id}` (share metadata), `/mcp`, `/feed.xml`, `/sitemap.xml`, `/robots.txt` go straight to it. All response headers (CSP etc.) sit at server level; an `add_header` inside a location would drop them. `sudo yuexiaxue` on the server (from `deploy/yuexiaxue`) does backup / verify / restore / rollback / reset-password. The backend runs as systemd unit `yuexiaxue` with secrets in `/etc/yuexiaxue/blog.env` on the server — never copy them into the repo. Files under `deploy/` must keep LF line endings (`.gitattributes`).

## Configuration

All backend settings in `server/src/main/resources/application.yml` are overridable by `BLOG_*` variables, read from real env vars or from `server/.env` (imported via `spring.config.import: optional:file:.env[.properties]`, resolved relative to the working directory, so start the backend from `server/`; real env vars win). See `server/.env.example`: DB URL/credentials (MySQL `my_blog_db`, auto-created), JWT secret/expiry, `BLOG_ADMIN_USERNAMES`, site/API URLs, CORS origins, upload dir (defaults to `<repo>/uploads`, served at `/uploads/**`). Frontend reads `VITE_API_BASE_URL` (default `http://localhost:4000`).

## Architecture

### Backend

Layered: `controller` → `service` (interface) → `service/impl` → `mapper` (MyBatis interfaces; complex SQL in `resources/mapper/*.xml`, simple ones via annotations). `map-underscore-to-camel-case` is on.

- **Schema**: Flyway migrations in `resources/db/migration`. Add a new `V<n>__*.sql`; never edit one that has shipped. Only add tables/columns so the previous version can still run after a rollback. Pre-Flyway databases are baselined at V1.
- **Auth**: `interceptors/LoginInterceptor` guards every path except those excluded in `config/WebConfig`. The web JWT is sent raw in the `Authorization` header — **no `Bearer` prefix**; it is renewed through the `X-Renewed-Token` response header. AI keys are `Bearer yxx_...`, only reach the REST endpoints allow-listed in `ApiKeyRules`, and carry scopes checked with `CurrentUser.requireScope` (a web login has no scope limit). The interceptor checks `UserMapper.isTokenActive` on every request, so password changes, disabling and account deletion revoke older tokens; issue tokens via `UserController.issueToken`. Services read the current user via `utils/CurrentUser`. Public GET endpoints (`isPublicRead`) still parse an optional token so fields like `likedByMe` reflect the viewer.
- **Admin**: usernames from `BLOG_ADMIN_USERNAMES` (`config/AdminPolicy`), not a DB role. `/admin/**` is guarded by `AdminInterceptor`. Registration needs an invite code; there is no e-mail, admins create one-time reset links.
- **MCP**: `mcp/BlogTools` exposes tools at `/mcp` (stateless Streamable HTTP) and calls the same services as the website. Tools run on the request thread, so `CurrentUser` works. Record writes made through a key with `AuditService.recordAi`.
- **Responses/errors**: every endpoint returns `common/ApiResponse` (`{success, message, data}`); paged lists use `PageResult`. Throw `common/BusinessException` with an HTTP status for expected failures; `GlobalExceptionHandler` maps it and validation errors to the proper status code.
- **Drafts**: `article.status` is `published` or `draft`. Visibility is enforced in services — another user's draft must look like a 404, except that the owner of an AI account can read, edit, publish and delete its drafts (`Article.isManagedBy`); public list SQL filters `status = 'published'`. Lists never return `content`; `ArticleSummarizer` fills excerpt, cover, images and reading time on save.
- **Denormalized counts**: `article.like_count` / `comment_count` / `last_comment_time` are recomputed from source tables (`ArticleMapper.refreshLikeCount` / `refreshCommentStats`) inside the same transaction after any like/comment change — never increment them by hand.
- **Search** (`ArticleMapper.xml` `pageFilter`): the ngram FULLTEXT index only narrows candidates; `LIKE` with escaped wildcards decides the match (ngram ignores punctuation). See `ArticleServiceImpl.toFulltextPhrase`.
- **Notifications**: business code calls `NotificationService.notify` / `retract`; deleting comments/articles/accounts must also delete their notifications.
- **Deleted users** are soft-deleted; queries anonymize them in SQL (`已注销用户`, null avatar, `authorDeleted`/`userDeleted`/`actorDeleted`).
- Login lockout (`LoginAttemptService`), rate limits (`RateLimiter.Rule`) and one-time upload links are in-memory and take a `Clock` for tests (`support/MutableClock`).
- Images go through `UploadStorage` (type by content, metadata stripped, 480/1200 px copies). `UploadCleanupService` deletes unreferenced uploads daily — a new place that stores an upload URL must be added to `UploadReferenceMapper`.

### Frontend

- All calls live in `api/index.js` on top of `utils/request.js` (token, renewal, global error toast unless `silent`, `yukiss:auth-expired` on 401).
- Module-level singletons: `useUser` (token, user, `isAdmin`, login dialog), `useSite` (owner-configured cover, tagline, pictures), `useNotifications` (unread count, 60 s polling), `useTheme`, `useSnow`.
- Colours, sizes and radii come only from `styles/tokens.css` (day and night sets). Base components are in `components/ui/` (dialogs and menus on Reka UI, icons from `@lucide/vue`); use `toast.*` and `await confirm({...})`.
- `router/index.js`: routes with `meta.requiresAuth` redirect to `/?login=1&redirect=...` when no token exists. `/editor/:id?` is one route on purpose: the address changes after the first save without remounting.
- `composables/useEditor.js` owns saving: device copy after 1 s, server copy of drafts after 5 s, published articles only on click, 409 on concurrent edits (`baseUpdateTime`).
- Markdown rendering goes through `utils/markdown.js` (markdown-it + DOMPurify) and `components/MarkdownContent.vue` (the only allowed `v-html`); images are limited to external http(s) and `/uploads/` paths. `utils/media.js` builds upload and thumbnail URLs.
- Small tools: a folder in `src/tools/` plus one line in `registry.js`; they run entirely in the browser.
- `web/index.html` contains `<!--share:start-->`/`<!--share:end-->` markers that `SharePageService` replaces; production CSP allows only same-origin scripts. Keep the home page's JS + CSS under 120 KB gzipped.

### Tests

Backend tests are mostly JUnit 5 + Mockito unit tests that construct `*ServiceImpl` with mocked mappers and set the current user via `ThreadLocalUtil.set(...)` (cleared in `@AfterEach`); `controller/ApiWebLayerTest` uses standalone MockMvc with the real interceptor and exception handler. `integration/*Test` start the real app against MySQL. `web/e2e` drives the production build in a browser on desktop/phone and light/dark, with axe checks.
