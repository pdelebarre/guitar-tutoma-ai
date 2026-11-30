import { useState } from 'react';
import type { Playlist, PlaylistTutorial, Tutorial } from '../../types';

// ─── Playlist Detail View ──────────────────────────────────────────────

interface PlaylistDetailViewProps {
  playlist: Playlist;
  allTutorials: Tutorial[];
  onBack: () => void;
  onNameUpdate: (name: string) => Promise<string | null>;
  onAddTutorial: (tutorialId: string) => Promise<void>;
  onRemoveTutorial: (tutorialId: string) => Promise<void>;
  onReorder: (tutorials: PlaylistTutorial[]) => Promise<void>;
}

export default function PlaylistDetailView({
  playlist,
  allTutorials,
  onBack,
  onNameUpdate,
  onAddTutorial,
  onRemoveTutorial,
  onReorder,
}: PlaylistDetailViewProps) {
  const [editing, setEditing] = useState(false);
  const [editName, setEditName] = useState(playlist.name);
  const [editError, setEditError] = useState<string | null>(null);
  const [selectedTutorialId, setSelectedTutorialId] = useState('');
  const [dragIndex, setDragIndex] = useState<number | null>(null);
  const [dragOverIndex, setDragOverIndex] = useState<number | null>(null);

  // Tutorials not already in the playlist
  const availableTutorials = allTutorials.filter(
    (t) => !playlist.tutorials.some((pt) => pt.tutorialId === t.id)
  );

  const handleSaveName = async () => {
    const trimmed = editName.trim();
    if (!trimmed) {
      setEditError('Playlist name cannot be empty.');
      return;
    }
    setEditError(null);
    const errorMsg = await onNameUpdate(trimmed);
    if (errorMsg) {
      setEditError(errorMsg);
    } else {
      setEditing(false);
    }
  };

  const handleCancelEdit = () => {
    setEditing(false);
    setEditName(playlist.name);
    setEditError(null);
  };

  const handleEditKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter') {
      handleSaveName();
    } else if (e.key === 'Escape') {
      handleCancelEdit();
    }
  };

  const handleAddTutorial = async () => {
    if (!selectedTutorialId) return;
    await onAddTutorial(selectedTutorialId);
    setSelectedTutorialId('');
  };

  // ─── Drag and Drop ────────────────────────────────────────────

  const handleDragStart = (index: number) => {
    setDragIndex(index);
  };

  const handleDragOver = (e: React.DragEvent, index: number) => {
    e.preventDefault();
    setDragOverIndex(index);
  };

  const handleDragLeave = () => {
    setDragOverIndex(null);
  };

  const handleDrop = async (targetIndex: number) => {
    if (dragIndex === null || dragIndex === targetIndex) {
      setDragIndex(null);
      setDragOverIndex(null);
      return;
    }

    const reordered = [...playlist.tutorials];
    const [moved] = reordered.splice(dragIndex, 1);
    reordered.splice(targetIndex, 0, moved);

    // Recalculate ordinal positions
    const updated = reordered.map((t, i) => ({ ...t, ordinalPosition: i }));

    setDragIndex(null);
    setDragOverIndex(null);

    await onReorder(updated);
  };

  const handleDragEnd = () => {
    setDragIndex(null);
    setDragOverIndex(null);
  };

  return (
    <>
      <div className="playlist-detail__header">
        <button
          className="playlist-detail__back-btn"
          onClick={onBack}
          type="button"
          aria-label="Back to playlists"
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <polyline points="15 18 9 12 15 6" />
          </svg>
          Back
        </button>

        {editing ? (
          <div className="playlist-detail__edit-name">
            <input
              className={`playlist-manager__input${editError ? ' playlist-manager__input--error' : ''}`}
              type="text"
              value={editName}
              onChange={(e) => {
                setEditName(e.target.value);
                if (editError) setEditError(null);
              }}
              onKeyDown={handleEditKeyDown}
              aria-label="Edit playlist name"
              autoFocus
            />
            <button
              className="playlist-manager__btn playlist-manager__btn--primary"
              onClick={handleSaveName}
              type="button"
            >
              Save
            </button>
            <button
              className="playlist-manager__btn"
              onClick={handleCancelEdit}
              type="button"
            >
              Cancel
            </button>
          </div>
        ) : (
          <>
            <h3 className="playlist-detail__name">{playlist.name}</h3>
            <button
              className="playlist-detail__edit-btn"
              onClick={() => {
                setEditing(true);
                setEditName(playlist.name);
              }}
              type="button"
              aria-label="Edit playlist name"
              title="Edit playlist name"
            >
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" />
                <path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" />
              </svg>
            </button>
          </>
        )}
      </div>

      {editError && (
        <p className="playlist-manager__validation-error" role="alert" style={{ marginBottom: '0.75rem' }}>
          {editError}
        </p>
      )}

      {/* Add tutorial section */}
      <div className="playlist-detail__add-section">
        <select
          className="playlist-detail__select"
          value={selectedTutorialId}
          onChange={(e) => setSelectedTutorialId(e.target.value)}
          aria-label="Select tutorial to add"
        >
          <option value="">— Select a tutorial to add —</option>
          {availableTutorials.map((t) => (
            <option key={t.id} value={t.id}>
              {t.name}
            </option>
          ))}
        </select>
        <button
          className="playlist-manager__btn playlist-manager__btn--primary"
          onClick={handleAddTutorial}
          disabled={!selectedTutorialId}
          type="button"
        >
          Add Tutorial
        </button>
      </div>

      {/* Tutorial list */}
      <p className="playlist-detail__section-title">
        Tutorials ({playlist.tutorials.length})
      </p>

      {playlist.tutorials.length === 0 ? (
        <p className="playlist-detail__empty">
          No tutorials in this playlist. Add one above.
        </p>
      ) : (
        <ul className="playlist-detail__tutorials">
          {playlist.tutorials.map((pt, index) => (
            <li
              key={pt.tutorialId}
              className={`playlist-detail__tutorial-item slide-up${
                dragIndex === index ? ' playlist-detail__tutorial-item--dragging' : ''
              }${dragOverIndex === index ? ' playlist-detail__tutorial-item--drag-over' : ''}`}
              style={{ animationDelay: `${index * 0.04}s` }}
              draggable
              onDragStart={() => handleDragStart(index)}
              onDragOver={(e) => handleDragOver(e, index)}
              onDragLeave={handleDragLeave}
              onDrop={() => handleDrop(index)}
              onDragEnd={handleDragEnd}
            >
              <span
                className="playlist-detail__drag-handle"
                aria-hidden="true"
                title="Drag to reorder"
              >
                <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                  <circle cx="9" cy="5" r="1.5" />
                  <circle cx="15" cy="5" r="1.5" />
                  <circle cx="9" cy="12" r="1.5" />
                  <circle cx="15" cy="12" r="1.5" />
                  <circle cx="9" cy="19" r="1.5" />
                  <circle cx="15" cy="19" r="1.5" />
                </svg>
              </span>
              <span className="playlist-detail__tutorial-position">
                {pt.ordinalPosition + 1}
              </span>
              <span className="playlist-detail__tutorial-name">
                {pt.tutorialName}
              </span>
              <button
                className="playlist-detail__tutorial-remove"
                onClick={() => onRemoveTutorial(pt.tutorialId)}
                type="button"
                aria-label={`Remove ${pt.tutorialName} from playlist`}
                title={`Remove ${pt.tutorialName}`}
              >
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                  <polyline points="3 6 5 6 21 6" />
                  <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2" />
                </svg>
              </button>
            </li>
          ))}
        </ul>
      )}
    </>
  );
}

