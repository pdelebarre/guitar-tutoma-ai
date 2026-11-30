# API Reference

Base URL: `/api` (the web app reaches it through nginx on the same origin; native clients use the backend port directly).

## Conventions

**Authentication.** Endpoints marked 🔒 need a signed-in user. Two ways to send the session:

| Client | How |
|--------|-----|
| Web app | `auth_token` cookie (httpOnly, `SameSite=Strict`, set by login/register). Requests that change data (`POST`, `PUT`, `DELETE`) **must also send `X-Requested-With: XMLHttpRequest`**, otherwise the cookie is ignored (CSRF protection). |
| iOS / other native clients | `Authorization: Bearer <token>` with the `token` returned by login/register. |

Tokens expire after 7 days (`JWT_EXPIRATION_MS`).

**Ownership.** Comments are public but only their author can edit or delete them (`403`). Annotations, playlists and per-tutorial preferences are private: another user's item answers `404`.

**Errors** are [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem documents (`Content-Type: application/problem+json`). For older clients the message is repeated in `error`:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Tutorial ID must be 1-100 letters, digits, hyphens or underscores",
  "error": "Tutorial ID must be 1-100 letters, digits, hyphens or underscores"
}
```

| Status | Meaning |
|--------|---------|
| `400` | Invalid input |
| `401` | Not signed in, or the session expired |
| `403` | Signed in, but not allowed (someone else's comment) |
| `404` | Not found (or someone else's private item) |
| `409` | Conflict: already exists, duplicate playlist entry, subtitle generation failed |
| `413` | Upload too large |
| `500` | Server error (no internal details are returned) |

**Tutorial IDs** are folder names: 1–100 letters, digits, `-` or `_`. `search` and `create` are reserved.

---

## Authentication

| Method | Path | Body | Response |
|--------|------|------|----------|
| `POST` | `/api/auth/register` | `{ username, email, password, displayName? }` | `200` `AuthResponse` + `Set-Cookie` |
| `POST` | `/api/auth/login` | `{ username, password }` | `200` `AuthResponse` + `Set-Cookie`; `401` on bad credentials |
| `POST` | `/api/auth/logout` | – | `204`, clears the cookie |
| `GET` | `/api/auth/me` 🔒 | – | `UserDto` |

Registration rules: username 3–100 characters (`A-Z a-z 0-9 . _ -`), valid email, password 8–255 characters. A taken username or email answers `409`.

```json
// AuthResponse
{ "userId": 1, "username": "alice", "displayName": "Alice", "token": "eyJhbGciOi..." }
// UserDto
{ "id": 1, "username": "alice", "email": "alice@example.com", "displayName": "Alice", "createdAt": "2026-11-30T10:00:00" }
```

---

## Tutorials

### List / get

| Method | Path | Response |
|--------|------|----------|
| `GET` | `/api/tutorials` | `Tutorial[]` (tutorials whose folder holds a video), sorted by name |
| `GET` | `/api/tutorials/{id}` | `Tutorial` or `404` |

```json
{
  "id": "stairway-to-heaven",
  "name": "Stairway to Heaven",
  "videoFilename": "lesson.mp4",
  "hasSubtitle": true,
  "hasTablature": true,
  "subtitleStatus": "READY",
  "metadataStatus": "RUNNING"
}
```

| Field | Meaning |
|-------|---------|
| `name` | Display name given at creation, otherwise derived from the ID (`my-song` → `My Song`) |
| `hasSubtitle` | Subtitles exist **or can still be generated** (false once generation failed) |
| `hasTablature` | A PDF is present |
| `subtitleStatus`, `metadataStatus` | `NONE`, `PENDING`, `RUNNING`, `READY` or `FAILED` |

Tutorials copied into the tutorials directory by hand appear after the next scan (at startup and every `TUTORIALS_RESCAN_INTERVAL_MS`, default 5 minutes).

### Create and upload 🔒

| Method | Path | Body (multipart) | Response |
|--------|------|------------------|----------|
| `POST` | `/api/tutorials` | `tutorialId`, `displayName?`, `video` (required), `pdf?` | `201` `TutorialUploadResponse` |
| `POST` | `/api/tutorials/create` | query/form params `tutorialId`, `displayName?` | `200` `{ tutorialId, displayName, message }` |
| `POST` | `/api/tutorials/{id}/upload-files` | `video?`, `pdf?` (at least one) | `200` `TutorialUploadResponse` |

`POST /api/tutorials` creates and uploads in one step (used by the web app). `create` followed by `upload-files` does the same in two steps (used by the iOS app). Uploading to an existing tutorial **replaces** its video (and its now outdated subtitles) or its PDF.

Uploads queue background work: a new video queues subtitle generation, a new PDF queues metadata extraction. Follow progress through the tutorial's `subtitleStatus` / `metadataStatus` or the jobs endpoint.

Rules: video extensions from `VIDEO_EXTENSIONS` (default `mp4, mkv, webm, avi, mov`), max `MAX_VIDEO_SIZE` (500 MB); PDFs must be real PDF files, max `MAX_PDF_SIZE` (50 MB). File names are reduced to safe names (`../My Tab.pdf` → `My_Tab.pdf`).

```json
// TutorialUploadResponse
{
  "tutorialId": "blues-in-e",
  "displayName": "Blues in E",
  "videoUploaded": true,
  "pdfUploaded": true,
  "videoFilename": "lesson.mp4",
  "pdfFilename": "tab.pdf",
  "message": "Files uploaded successfully",
  "jobs": [ { "id": 12, "type": "SUBTITLES", "status": "PENDING", ... }, { "id": 13, "type": "METADATA", ... } ]
}
```

### Media

| Method | Path | Response |
|--------|------|----------|
| `GET` | `/api/tutorials/{id}/video` | The video. Supports `Range` requests: with a `Range` header `206 Partial Content`, without one the whole file with `200`. |
| `GET` | `/api/tutorials/{id}/tablature` | The PDF (`application/pdf`), or `404` |
| `GET` | `/api/tutorials/{id}/subtitle` | Subtitles as WebVTT (`text/vtt`) |

Subtitle states:

| Response | Meaning | Client should |
|----------|---------|---------------|
| `200` | Subtitles ready | use them |
| `404` + `"subtitleStatus": "PENDING"/"RUNNING"` | Being generated (the first request queues generation) | poll again in a few seconds |
| `409` + `"subtitleStatus": "FAILED"` | Generation failed | stop polling; a signed-in user can retry (below) |

### Metadata, jobs and search

| Method | Path | Response |
|--------|------|----------|
| `GET` | `/api/tutorials/{id}/metadata` | `TutorialMetadata`, or `404` if none extracted yet |
| `GET` | `/api/tutorials/{id}/jobs` | `Job[]`, newest first |
| `POST` | `/api/tutorials/{id}/jobs/{type}` 🔒 | Re-run `subtitles` or `metadata`: `202` `Job` |
| `GET` | `/api/tutorials/search?q=…&n=10` | Semantic search over PDF text, `n` 1–50 |
| `GET` | `/api/tutorials/search/health` | `{ "chromaService": "healthy" \| "unreachable", "status": "ok" \| "degraded" }` |

```json
// TutorialMetadata
{ "tutorialId": "blues-in-e", "title": "Blues in E", "tuning": "Standard", "musicalKey": "E major",
  "difficulty": "Intermediate", "techniques": "bends, slides", "genre": "Blues", "extractedAt": "2026-11-30T10:05:00" }

// Job
{ "id": 13, "tutorialId": "blues-in-e", "type": "METADATA", "status": "FAILED",
  "errorMessage": "extract_metadata timed out after 10 min", "attempts": 1,
  "createdAt": "...", "startedAt": "...", "finishedAt": "..." }

// Search response
{ "query": "slow blues", "totalResults": 1, "results": [
  { "tutorialId": "blues-in-e", "title": "Blues in E", "name": "Blues in E", "tuning": "Standard",
    "musicalKey": "E major", "difficulty": "Intermediate", "techniques": "bends", "genre": "Blues",
    "hasSubtitle": true, "hasTablature": true, "relevanceScore": 0.82, "matchedChunks": ["..."] } ] }
```

Jobs run one at a time by default (`JOBS_CONCURRENCY`), with timeouts (`SUBTITLE_TIMEOUT_MINUTES`, `OLLAMA_TIMEOUT_SECONDS`). A job running when the server stops is re-queued at the next start. A failed job stays failed until retried.

---

## Comments

Public to read; writing requires sign-in; only the author may edit or delete.

| Method | Path | Body | Response |
|--------|------|------|----------|
| `GET` | `/api/tutorials/{id}/comments` | – | `Comment[]`, newest first |
| `POST` | `/api/tutorials/{id}/comments` 🔒 | `{ text }` (1–10 000 chars) | `201` `Comment` |
| `PUT` | `/api/tutorials/{id}/comments/{commentId}` 🔒 | `{ text }` | `Comment`; `403` if not yours |
| `DELETE` | `/api/tutorials/{id}/comments/{commentId}` 🔒 | – | `204`; `403` if not yours |

```json
{ "id": 7, "tutorialId": "blues-in-e", "text": "Great lesson", "createdAt": "...", "updatedAt": null,
  "userId": 1, "authorName": "Alice", "editable": true }
```

`editable` is true when the caller wrote the comment. Comments written before accounts existed have `userId: null` and cannot be changed.

## Annotations 🔒

Private PDF annotations of the signed-in user.

| Method | Path | Body | Response |
|--------|------|------|----------|
| `GET` | `/api/tutorials/{id}/annotations` | – | `Annotation[]` |
| `POST` | `/api/tutorials/{id}/annotations` | `AnnotationInput` | `201` `Annotation` |
| `PUT` | `/api/tutorials/{id}/annotations/{annotationId}` | `AnnotationInput` | `Annotation` |
| `DELETE` | `/api/tutorials/{id}/annotations/{annotationId}` | – | `204` |

```json
// AnnotationInput (x, y, width, height are percentages of the page, all >= 0)
{ "pageNumber": 1, "x": 10.5, "y": 20, "width": 30, "height": 4,
  "content": "watch the bend", "type": "highlight", "strokeData": "[{\"x\":10,\"y\":20}]", "color": "#FFD700" }
```

`type` is one of `text`, `underline`, `highlight`, `drawing`.

## Playlists 🔒

The signed-in user's playlists.

| Method | Path | Body | Response |
|--------|------|------|----------|
| `GET` | `/api/playlists` | – | `Playlist[]` |
| `POST` | `/api/playlists` | `{ name }` | `201` `Playlist` |
| `GET` | `/api/playlists/{id}` | – | `Playlist` |
| `PUT` | `/api/playlists/{id}` | `{ name }` | `Playlist` |
| `DELETE` | `/api/playlists/{id}` | – | `204` |
| `POST` | `/api/playlists/{id}/tutorials` | `{ tutorialId }` | `201` `Playlist`; `409` if already in it |
| `PUT` | `/api/playlists/{id}/tutorials` | `{ tutorialIds: [...] }` (new order) | `Playlist` |
| `DELETE` | `/api/playlists/{id}/tutorials/{tutorialId}` | – | `204` |

```json
{ "id": 3, "name": "Warm-ups", "createdAt": "...",
  "tutorials": [ { "tutorialId": "blues-in-e", "tutorialName": "Blues in E", "ordinalPosition": 0 } ] }
```

## Preferences 🔒

| Method | Path | Body | Response |
|--------|------|------|----------|
| `GET` | `/api/preferences` | – | All of the user's tutorial preferences: `Preference[]` |
| `GET` | `/api/tutorials/{id}/preferences` | – | `Preference` (defaults: `Beginner`, not favourite) |
| `PUT` | `/api/tutorials/{id}/preferences` | `{ difficultyLevel, favorite }` | `Preference` |
| `GET` | `/api/user/preferences` | – | `UserPreference` |
| `PUT` | `/api/user/preferences` | Any subset of `{ theme, defaultDifficultyFilter, defaultSortDirection, itemsPerPage }` | `UserPreference` |

`theme` is `light` or `dark`, `defaultSortDirection` is `asc` or `desc`, `itemsPerPage` is 1–200.

## Health

`GET /actuator/health` (public) is used by the Docker health check.
