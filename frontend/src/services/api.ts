import type {
  Tutorial,
  Comment,
  Annotation,
  Preference,
  Playlist,
  TutorialMetadata,
  SearchResponse,
  RegisterRequest,
  LoginRequest,
  AuthResponse,
  UserDto,
  UserPreference,
  TutorialUploadResponse,
  ProcessingJob,
  JobType,
} from '../types';

// --- Error classes ---

/** Human-readable message from an RFC 9457 problem body (or the legacy `{ error }` body). */
export function problemMessage(body: unknown): string | undefined {
  if (body && typeof body === 'object') {
    const b = body as Record<string, unknown>;
    if (typeof b.detail === 'string') return b.detail;
    if (typeof b.error === 'string') return b.error;
  }
  return undefined;
}

export class ApiError extends Error {
  constructor(
    public status: number,
    public statusText: string,
    public body: unknown
  ) {
    const detail = problemMessage(body);
    super(`API error ${status}: ${statusText}${detail ? `: ${detail}` : ''}`);
    this.name = 'ApiError';
  }

  /** The server's explanation, suitable for showing to the user. */
  get userMessage(): string {
    return problemMessage(this.body) ?? this.statusText;
  }
}

export class NotFoundError extends ApiError {
  constructor(body: unknown) {
    super(404, 'Not Found', body);
    this.name = 'NotFoundError';
  }
}

export class ValidationError extends ApiError {
  constructor(body: unknown) {
    super(400, 'Bad Request', body);
    this.name = 'ValidationError';
  }
}

export class UnauthorizedError extends ApiError {
  constructor(body: unknown) {
    super(401, 'Unauthorized', body);
    this.name = 'UnauthorizedError';
  }
}

export class ServerError extends ApiError {
  constructor(status: number, body: unknown) {
    super(status, 'Server Error', body);
    this.name = 'ServerError';
  }
}

/** Best message to show for any error thrown by this module. */
export function errorMessage(err: unknown, fallback = 'Something went wrong'): string {
  if (err instanceof ApiError) return err.userMessage;
  if (err instanceof Error && err.message) return err.message;
  return fallback;
}

// --- Session expiry ---

type UnauthorizedListener = () => void;
let unauthorizedListener: UnauthorizedListener | null = null;

/**
 * Called whenever the API answers 401, so the auth state can be cleared.
 * The session itself lives in an httpOnly cookie the app cannot read.
 */
export function onUnauthorized(listener: UnauthorizedListener | null): void {
  unauthorizedListener = listener;
}

// --- Centralized fetch wrapper ---

/**
 * Every request sends the session cookie (same origin) and the X-Requested-With
 * header, without which the backend ignores the cookie on state-changing requests
 * (CSRF protection).
 */
async function request<T>(url: string, options: RequestInit = {}): Promise<T> {
  const isForm = options.body instanceof FormData;
  const response = await fetch(url, {
    ...options,
    credentials: 'same-origin',
    headers: {
      'X-Requested-With': 'XMLHttpRequest',
      ...(isForm ? {} : { 'Content-Type': 'application/json' }),
      ...options.headers,
    },
  });

  if (!response.ok) {
    let body: unknown;
    try {
      body = await response.json();
    } catch {
      body = { error: response.statusText };
    }

    if (response.status === 401) {
      unauthorizedListener?.();
      throw new UnauthorizedError(body);
    }
    if (response.status === 404) throw new NotFoundError(body);
    if (response.status === 400) throw new ValidationError(body);
    if (response.status >= 500) throw new ServerError(response.status, body);
    throw new ApiError(response.status, response.statusText, body);
  }

  if (response.status === 204 || response.status === 205) {
    return undefined as T;
  }
  return response.json() as Promise<T>;
}

const json = (method: string, data: unknown): RequestInit => ({
  method,
  body: JSON.stringify(data),
});

const enc = encodeURIComponent;

// --- Tutorials ---

export function listTutorials(): Promise<Tutorial[]> {
  return request<Tutorial[]>('/api/tutorials');
}

export function getTutorial(id: string): Promise<Tutorial> {
  return request<Tutorial>(`/api/tutorials/${enc(id)}`);
}

export function getVideoUrl(tutorialId: string): string {
  return `/api/tutorials/${enc(tutorialId)}/video`;
}

export function getSubtitleUrl(tutorialId: string): string {
  return `/api/tutorials/${enc(tutorialId)}/subtitle`;
}

export function getTablatureUrl(tutorialId: string): string {
  return `/api/tutorials/${enc(tutorialId)}/tablature`;
}

/** Creates a tutorial and uploads its files in one request. */
export function createTutorialWithFiles(
  tutorialId: string,
  displayName: string | undefined,
  videoFile: File,
  pdfFile?: File
): Promise<TutorialUploadResponse> {
  const form = new FormData();
  form.append('tutorialId', tutorialId);
  if (displayName) form.append('displayName', displayName);
  form.append('video', videoFile);
  if (pdfFile) form.append('pdf', pdfFile);
  return request<TutorialUploadResponse>('/api/tutorials', { method: 'POST', body: form });
}

/** Adds or replaces the video and/or PDF of an existing tutorial. */
export function uploadTutorialFiles(
  tutorialId: string,
  videoFile?: File,
  pdfFile?: File
): Promise<TutorialUploadResponse> {
  const form = new FormData();
  if (videoFile) form.append('video', videoFile);
  if (pdfFile) form.append('pdf', pdfFile);
  return request<TutorialUploadResponse>(`/api/tutorials/${enc(tutorialId)}/upload-files`, {
    method: 'POST',
    body: form,
  });
}

export function getTutorialMetadata(tutorialId: string): Promise<TutorialMetadata> {
  return request<TutorialMetadata>(`/api/tutorials/${enc(tutorialId)}/metadata`);
}

export function getJobs(tutorialId: string): Promise<ProcessingJob[]> {
  return request<ProcessingJob[]>(`/api/tutorials/${enc(tutorialId)}/jobs`);
}

/** Re-runs subtitle generation or metadata extraction. */
export function retryJob(tutorialId: string, type: JobType): Promise<ProcessingJob> {
  return request<ProcessingJob>(`/api/tutorials/${enc(tutorialId)}/jobs/${type.toLowerCase()}`, {
    method: 'POST',
  });
}

export function searchTutorials(query: string, nResults: number = 10): Promise<SearchResponse> {
  return request<SearchResponse>(`/api/tutorials/search?q=${enc(query)}&n=${nResults}`);
}

export function getSearchHealth(): Promise<{ chromaService: string; status: string }> {
  return request('/api/tutorials/search/health');
}

// --- Comments ---

export function getComments(tutorialId: string): Promise<Comment[]> {
  return request<Comment[]>(`/api/tutorials/${enc(tutorialId)}/comments`);
}

export async function createComment(tutorialId: string, text: string): Promise<Comment> {
  const sanitized = text.trim();
  if (!sanitized) throw new Error('Comment text cannot be empty');
  return request<Comment>(`/api/tutorials/${enc(tutorialId)}/comments`, json('POST', { text: sanitized }));
}

export async function updateComment(tutorialId: string, commentId: number, text: string): Promise<Comment> {
  const sanitized = text.trim();
  if (!sanitized) throw new Error('Comment text cannot be empty');
  return request<Comment>(
    `/api/tutorials/${enc(tutorialId)}/comments/${commentId}`,
    json('PUT', { text: sanitized })
  );
}

export function deleteComment(tutorialId: string, commentId: number): Promise<void> {
  return request<void>(`/api/tutorials/${enc(tutorialId)}/comments/${commentId}`, { method: 'DELETE' });
}

// --- Annotations (private to the signed-in user) ---

export type AnnotationInput = Omit<Annotation, 'id' | 'tutorialId' | 'createdAt'>;

function checkAnnotation(annotation: AnnotationInput) {
  if (annotation.content != null && annotation.content.trim() === '') {
    throw new Error('Annotation content cannot be empty');
  }
}

export function getAnnotations(tutorialId: string): Promise<Annotation[]> {
  return request<Annotation[]>(`/api/tutorials/${enc(tutorialId)}/annotations`);
}

export async function createAnnotation(tutorialId: string, annotation: AnnotationInput): Promise<Annotation> {
  checkAnnotation(annotation);
  return request<Annotation>(`/api/tutorials/${enc(tutorialId)}/annotations`, json('POST', annotation));
}

export async function updateAnnotation(
  tutorialId: string,
  annotationId: number,
  annotation: AnnotationInput
): Promise<Annotation> {
  checkAnnotation(annotation);
  return request<Annotation>(
    `/api/tutorials/${enc(tutorialId)}/annotations/${annotationId}`,
    json('PUT', annotation)
  );
}

export function deleteAnnotation(tutorialId: string, annotationId: number): Promise<void> {
  return request<void>(`/api/tutorials/${enc(tutorialId)}/annotations/${annotationId}`, { method: 'DELETE' });
}

// --- Per-tutorial preferences (signed-in user) ---

export function getMyPreferences(): Promise<Preference[]> {
  return request<Preference[]>('/api/preferences');
}

export function getPreferences(tutorialId: string): Promise<Preference> {
  return request<Preference>(`/api/tutorials/${enc(tutorialId)}/preferences`);
}

export function updatePreferences(
  tutorialId: string,
  preferences: Omit<Preference, 'tutorialId'>
): Promise<Preference> {
  return request<Preference>(`/api/tutorials/${enc(tutorialId)}/preferences`, json('PUT', preferences));
}

// --- Playlists (signed-in user) ---

export function getPlaylists(): Promise<Playlist[]> {
  return request<Playlist[]>('/api/playlists');
}

export async function createPlaylist(name: string): Promise<Playlist> {
  const sanitized = name.trim();
  if (!sanitized) throw new Error('Playlist name cannot be empty');
  return request<Playlist>('/api/playlists', json('POST', { name: sanitized }));
}

export function getPlaylist(id: number): Promise<Playlist> {
  return request<Playlist>(`/api/playlists/${id}`);
}

export function updatePlaylistName(id: number, name: string): Promise<Playlist> {
  return request<Playlist>(`/api/playlists/${id}`, json('PUT', { name }));
}

export function deletePlaylist(id: number): Promise<void> {
  return request<void>(`/api/playlists/${id}`, { method: 'DELETE' });
}

export function addTutorialToPlaylist(playlistId: number, tutorialId: string): Promise<Playlist> {
  return request<Playlist>(`/api/playlists/${playlistId}/tutorials`, json('POST', { tutorialId }));
}

export function reorderPlaylistTutorials(playlistId: number, tutorialIds: string[]): Promise<Playlist> {
  return request<Playlist>(`/api/playlists/${playlistId}/tutorials`, json('PUT', { tutorialIds }));
}

export function removeTutorialFromPlaylist(playlistId: number, tutorialId: string): Promise<void> {
  return request<void>(`/api/playlists/${playlistId}/tutorials/${enc(tutorialId)}`, { method: 'DELETE' });
}

// --- Auth ---
// The session token is kept by the browser in an httpOnly cookie set by the server;
// it is never stored where scripts could read it.

export function register(data: RegisterRequest): Promise<AuthResponse> {
  return request<AuthResponse>('/api/auth/register', json('POST', data));
}

export function login(data: LoginRequest): Promise<AuthResponse> {
  return request<AuthResponse>('/api/auth/login', json('POST', data));
}

export function logout(): Promise<void> {
  return request<void>('/api/auth/logout', { method: 'POST' });
}

/** The signed-in user, or null when there is no valid session. */
export async function getCurrentUser(): Promise<UserDto | null> {
  const response = await fetch('/api/auth/me', {
    credentials: 'same-origin',
    headers: { 'X-Requested-With': 'XMLHttpRequest' },
  });
  if (response.status === 401) return null;
  if (!response.ok) throw new ApiError(response.status, response.statusText, null);
  return response.json() as Promise<UserDto>;
}

// --- User Preferences ---

export function getUserPreferences(): Promise<UserPreference> {
  return request<UserPreference>('/api/user/preferences');
}

export function updateUserPreferences(
  data: Partial<Omit<UserPreference, 'userId' | 'updatedAt'>>
): Promise<UserPreference> {
  return request<UserPreference>('/api/user/preferences', json('PUT', data));
}
