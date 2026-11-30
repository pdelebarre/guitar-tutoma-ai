# Security Architecture

How users sign in, how requests are authorised, and how files on disk are protected.

## Overview

```mermaid
graph LR
  WEB["Web app<br/>(cookie)"] -->|"auth_token cookie<br/>+ X-Requested-With"| NGINX["nginx<br/>/api proxy"]
  IOS["iOS app<br/>(Keychain)"] -->|"Authorization: Bearer"| API
  NGINX --> API["Spring Boot API"]
  API --> FILTER["JwtAuthenticationFilter"]
  FILTER --> RULES["SecurityConfig rules"]
  RULES --> CTRL["Controllers<br/>@CurrentUserId"]
  CTRL --> SVC["Services<br/>ownership checks"]
  SVC --> STORE["TutorialStorage<br/>path validation"]
```

| Layer | Class | Responsibility |
|-------|-------|----------------|
| Token | `security/JwtTokenProvider` | Signs and verifies HS256/384 JWTs; refuses to start without a strong `JWT_SECRET` |
| Cookie | `security/AuthCookies` | Builds the httpOnly `auth_token` cookie |
| Filter | `security/JwtAuthenticationFilter` | Reads the Bearer header or the cookie; CSRF guard for cookies |
| Rules | `config/SecurityConfig` | Public GET endpoints; everything else requires a user; 401 when not signed in |
| Identity | `security/CurrentUserId` + resolver | Injects the user ID into controllers (`required = false` for optional) |
| Ownership | `CommentService`, `AnnotationService`, `PlaylistService`, `PreferenceService` | Users can only change their own data |
| Files | `storage/TutorialStorage` | The only class that touches the tutorials directory |
| Errors | `exception/GlobalExceptionHandler` | Problem responses without stack traces or internal messages |

## Accounts and passwords

- Passwords are hashed with BCrypt. Minimum length 8.
- Login checks a dummy hash when the username does not exist, so response time does not reveal which usernames exist. Bad credentials answer `401 Invalid username or password`.
- A taken username or email answers `409`.

## Tokens

- JWT, subject = user ID, signed with `JWT_SECRET` (Base64, at least 32 bytes; generate with `openssl rand -base64 48`).
- **There is no default secret.** The application fails to start if `JWT_SECRET` is missing, not Base64 or too short. The `local` profile (H2 development) has its own development-only secret.
- Lifetime: 7 days (`JWT_EXPIRATION_MS`). Tokens are stateless; signing out removes the cookie but a copied token stays valid until it expires. Rotate `JWT_SECRET` to invalidate every token at once.

## Web sessions: httpOnly cookie

Login and register set:

```
Set-Cookie: auth_token=<jwt>; Path=/api; Max-Age=604800; HttpOnly; SameSite=Strict[; Secure]
```

- `HttpOnly`: page scripts, including injected ones (XSS), cannot read the token. The web app never stores it; it learns who is signed in from `GET /api/auth/me`.
- `SameSite=Strict`: browsers do not send the cookie with requests started from other sites.
- `Secure`: set `AUTH_COOKIE_SECURE=true` when the app is served over HTTPS.
- `POST /api/auth/logout` clears the cookie.

### CSRF

Because the browser attaches the cookie automatically, the filter only accepts the cookie on `POST`/`PUT`/`DELETE` when the request also carries `X-Requested-With`. A page on another site cannot add that header to a cross-origin request without a CORS preflight, which the API rejects for origins not listed in `CORS_ALLOWED_ORIGINS`. Bearer-token requests are not affected (another site cannot make the browser send them).

## Native clients

The iOS app stores the `token` from the login response in the Keychain and sends `Authorization: Bearer <token>`. The header takes precedence over the cookie.

## Authorisation rules

Public (no sign-in), `GET` only:

```
/api/tutorials                     /api/tutorials/{id}
/api/tutorials/{id}/video          /api/tutorials/{id}/subtitle
/api/tutorials/{id}/tablature      /api/tutorials/{id}/metadata
/api/tutorials/{id}/comments       /api/tutorials/{id}/jobs
/api/tutorials/search              /api/tutorials/search/health
/actuator/health
```

Also public: `POST /api/auth/register`, `/login`, `/logout`. **Everything else requires a signed-in user** and answers `401` otherwise.

### Ownership

| Data | Read | Change |
|------|------|--------|
| Comments | Everyone | Author only (`403` for others) |
| Annotations | Owner only | Owner only (`404` for others) |
| Playlists | Owner only | Owner only (`404` for others) |
| Tutorial preferences | Owner only | Owner only |
| Tutorials (files) | Everyone | Any signed-in user |

Answering `404` for someone else's private item avoids revealing that it exists. Data created before accounts existed has no owner: old comments stay visible but read-only; old annotations, playlists and shared preferences are no longer shown.

## File system

All file access goes through `TutorialStorage`:

- Tutorial IDs must match `[A-Za-z0-9_-]{1,100}`, and the resolved folder must be a direct child of the tutorials directory. `search` and `create` are reserved.
- Uploaded file names are reduced to their last path component, unusual characters replaced and leading dots removed (`../../evil.pdf` → `evil.pdf`).
- Uploads are written to a temporary file and moved into place, so a failed upload never leaves a partial file.
- Videos must have an allowed extension and size; PDFs must also start with the PDF signature.
- The Python helper scripts receive only paths built by the backend, through `ProcessBuilder` argument lists (no shell), and are killed when they exceed their timeout.

## Transport and headers

- nginx serves the web app and proxies `/api` on the same origin, so browsers need no CORS for normal use.
- nginx sends `Content-Security-Policy` (`default-src 'self'`, no inline scripts), `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy` and `Strict-Transport-Security`.
- Error responses never include stack traces or exception messages from inside the server.

## Deployment checklist

- [ ] `JWT_SECRET` set to a fresh random value (`openssl rand -base64 48`)
- [ ] `DB_PASSWORD` set
- [ ] HTTPS in front of the app and `AUTH_COOKIE_SECURE=true`
- [ ] `CORS_ALLOWED_ORIGINS` lists only origins that really serve the web app
- [ ] Only the frontend (and, if the iOS app needs it, the backend) port is published

## Known limitations

- No token revocation list: a stolen token is valid until it expires (rotate `JWT_SECRET` if needed).
- No rate limiting on login. Put the app behind a reverse proxy with rate limiting if it is exposed to the internet.
- Any signed-in user can add or replace tutorial files; there are no admin roles.
