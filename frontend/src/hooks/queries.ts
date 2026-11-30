import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import * as api from '../services/api';
import { NotFoundError } from '../services/api';
import { useAuth } from '../context/AuthContext';
import type { Preference, ProcessingStatus, Tutorial } from '../types';

/**
 * Query keys. Everything under ['me'] belongs to the signed-in user and is dropped
 * on sign-in/sign-out.
 */
export const keys = {
  tutorials: ['tutorials'] as const,
  tutorial: (id: string) => ['tutorials', id] as const,
  metadata: (id: string) => ['tutorials', id, 'metadata'] as const,
  jobs: (id: string) => ['tutorials', id, 'jobs'] as const,
  comments: (id: string) => ['tutorials', id, 'comments'] as const,
  search: (q: string) => ['search', q] as const,
  myPreferences: ['me', 'preferences'] as const,
  preference: (id: string) => ['me', 'preferences', id] as const,
  annotations: (id: string) => ['me', 'annotations', id] as const,
  playlists: ['me', 'playlists'] as const,
  userPreferences: ['me', 'user-preferences'] as const,
};

const isBusy = (s?: ProcessingStatus) => s === 'PENDING' || s === 'RUNNING';

export function useTutorials() {
  return useQuery({ queryKey: keys.tutorials, queryFn: api.listTutorials });
}

/** One tutorial; polls while its subtitles or metadata are being processed. */
export function useTutorial(id: string | undefined) {
  return useQuery({
    queryKey: keys.tutorial(id ?? ''),
    queryFn: () => api.getTutorial(id!),
    enabled: !!id,
    refetchInterval: (query) => {
      const t = query.state.data as Tutorial | undefined;
      return t && (isBusy(t.subtitleStatus) || isBusy(t.metadataStatus)) ? 5000 : false;
    },
  });
}

/**
 * Extracted metadata, or null when there is none. Only asks the server once the
 * tutorial reports metadata as READY (or FAILED, where an earlier run may have
 * succeeded), so the page doesn't trigger 404s while nothing has been extracted.
 */
export function useMetadata(id: string, metadataStatus?: ProcessingStatus) {
  const mayExist = metadataStatus === 'READY' || metadataStatus === 'FAILED';
  return useQuery({
    queryKey: [...keys.metadata(id), metadataStatus],
    enabled: mayExist,
    queryFn: async () => {
      try {
        return await api.getTutorialMetadata(id);
      } catch (err) {
        if (err instanceof NotFoundError) return null;
        throw err;
      }
    },
  });
}

/** Background jobs of a tutorial, newest first. */
export function useJobs(id: string, enabled: boolean) {
  return useQuery({ queryKey: [...keys.jobs(id)], queryFn: () => api.getJobs(id), enabled });
}

/** The signed-in user's preferences for every tutorial, keyed by tutorial id. */
export function useMyPreferences() {
  const { user } = useAuth();
  return useQuery({
    queryKey: keys.myPreferences,
    queryFn: async () => {
      const list = await api.getMyPreferences();
      return Object.fromEntries(list.map((p) => [p.tutorialId, p])) as Record<string, Preference>;
    },
    enabled: !!user,
  });
}

export function useDebouncedValue<T>(value: T, delayMs: number): T {
  const [debounced, setDebounced] = useState(value);
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delayMs);
    return () => clearTimeout(timer);
  }, [value, delayMs]);
  return debounced;
}

/** Semantic search over tutorial content, debounced; disabled for an empty query. */
export function useSemanticSearch(query: string) {
  const debounced = useDebouncedValue(query.trim(), 400);
  return useQuery({
    queryKey: keys.search(debounced),
    queryFn: () => api.searchTutorials(debounced, 10),
    enabled: debounced.length > 0,
    retry: false,
  });
}
