import { useEffect, useState, useCallback } from 'react';
import {
  getPlaylists,
  createPlaylist,
  getPlaylist,
  updatePlaylistName,
  deletePlaylist,
  addTutorialToPlaylist,
  reorderPlaylistTutorials,
  removeTutorialFromPlaylist,
  listTutorials,
  ValidationError,
} from '../services/api';
import type { Playlist, PlaylistTutorial, Tutorial } from '../types';
import PlaylistListView from '../components/playlists/PlaylistListView';
import PlaylistDetailView from '../components/playlists/PlaylistDetailView';
import ConfirmDialog from '../components/ConfirmDialog';
import './PlaylistManager.css';

// ─── Skeleton Loading ──────────────────────────────────────────────────

function SkeletonItems() {
  return (
    <div className="playlist-manager__skeleton-list" role="status" aria-label="Loading playlists">
      {Array.from({ length: 4 }).map((_, i) => (
        <div key={i} className="playlist-manager__skeleton-item skeleton" />
      ))}
    </div>
  );
}

// ─── Main PlaylistManager Component ────────────────────────────────────

export default function PlaylistManager() {
  const [playlists, setPlaylists] = useState<Playlist[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [confirmDeleteId, setConfirmDeleteId] = useState<number | null>(null);

  // Detail view state
  const [selectedPlaylist, setSelectedPlaylist] = useState<Playlist | null>(null);
  const [allTutorials, setAllTutorials] = useState<Tutorial[]>([]);

  const fetchPlaylists = useCallback(async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await getPlaylists();
      setPlaylists(data);
    } catch {
      setError('Failed to load playlists.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchPlaylists();
  }, [fetchPlaylists]);

  // ─── List View Handlers ──────────────────────────────────────

  const handleCreate = async (name: string): Promise<string | null> => {
    try {
      const created = await createPlaylist(name);
      setPlaylists((prev) => [...prev, created]);
      return null;
    } catch (err) {
      if (err instanceof ValidationError) {
        return err.userMessage || 'Validation error.';
      }
      return 'Failed to create playlist.';
    }
  };

  const handleDeleteRequest = (id: number) => {
    setConfirmDeleteId(id);
  };

  const handleConfirmDelete = async () => {
    if (confirmDeleteId === null) return;
    const id = confirmDeleteId;
    setConfirmDeleteId(null);
    try {
      await deletePlaylist(id);
      setPlaylists((prev) => prev.filter((p) => p.id !== id));
    } catch {
      setError('Failed to delete playlist.');
    }
  };

  const handleCancelDelete = () => {
    setConfirmDeleteId(null);
  };

  const handleView = async (id: number) => {
    try {
      setError(null);
      const [playlist, tutorials] = await Promise.all([
        getPlaylist(id),
        listTutorials(),
      ]);
      setSelectedPlaylist(playlist);
      setAllTutorials(tutorials);
    } catch {
      setError('Failed to load playlist details.');
    }
  };

  // ─── Detail View Handlers ─────────────────────────────────────

  const handleBack = () => {
    setSelectedPlaylist(null);
    // Refresh the list to pick up any changes
    fetchPlaylists();
  };

  const handleNameUpdate = async (name: string): Promise<string | null> => {
    if (!selectedPlaylist) return 'No playlist selected.';
    try {
      const updated = await updatePlaylistName(selectedPlaylist.id, name);
      setSelectedPlaylist((prev) =>
        prev ? { ...prev, name: updated.name } : prev
      );
      return null;
    } catch (err) {
      if (err instanceof ValidationError) {
        return err.userMessage || 'Validation error.';
      }
      return 'Failed to update playlist name.';
    }
  };

  const handleAddTutorial = async (tutorialId: string) => {
    if (!selectedPlaylist) return;
    try {
      await addTutorialToPlaylist(selectedPlaylist.id, tutorialId);
      // Refresh the playlist to get updated tutorials with ordinals
      const refreshed = await getPlaylist(selectedPlaylist.id);
      setSelectedPlaylist(refreshed);
    } catch {
      setError('Failed to add tutorial to playlist.');
    }
  };

  const handleRemoveTutorial = async (tutorialId: string) => {
    if (!selectedPlaylist) return;
    try {
      await removeTutorialFromPlaylist(selectedPlaylist.id, tutorialId);
      const refreshed = await getPlaylist(selectedPlaylist.id);
      setSelectedPlaylist(refreshed);
    } catch {
      setError('Failed to remove tutorial from playlist.');
    }
  };

  const handleReorder = async (reorderedTutorials: PlaylistTutorial[]) => {
    if (!selectedPlaylist) return;
    try {
      const tutorialIds = reorderedTutorials.map((t) => t.tutorialId);
      await reorderPlaylistTutorials(selectedPlaylist.id, tutorialIds);
      // Optimistically update the local state
      setSelectedPlaylist((prev) =>
        prev ? { ...prev, tutorials: reorderedTutorials } : prev
      );
    } catch {
      // Revert by re-fetching
      try {
        const refreshed = await getPlaylist(selectedPlaylist.id);
        setSelectedPlaylist(refreshed);
      } catch {
        setError('Failed to reorder tutorials.');
      }
    }
  };

  // ─── Render ───────────────────────────────────────────────────

  return (
    <div className="playlist-manager page">
      <h2>Playlists</h2>

      {error && (
        <div className="playlist-manager__error" role="alert">
          {error}
        </div>
      )}

      {loading && !selectedPlaylist ? (
        <SkeletonItems />
      ) : selectedPlaylist ? (
        <PlaylistDetailView
          playlist={selectedPlaylist}
          allTutorials={allTutorials}
          onBack={handleBack}
          onNameUpdate={handleNameUpdate}
          onAddTutorial={handleAddTutorial}
          onRemoveTutorial={handleRemoveTutorial}
          onReorder={handleReorder}
        />
      ) : (
        <PlaylistListView
          playlists={playlists}
          onView={handleView}
          onDelete={handleDeleteRequest}
          onCreate={handleCreate}
        />
      )}

      {/* Confirmation dialog */}
      {confirmDeleteId !== null && (
        <ConfirmDialog
          classPrefix="playlist-manager"
          message="Are you sure you want to delete this playlist?"
          onConfirm={handleConfirmDelete}
          onCancel={handleCancelDelete}
        />
      )}
    </div>
  );
}
