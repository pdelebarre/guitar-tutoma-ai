import { useState } from 'react';
import type { Playlist } from '../../types';

// ─── Playlist List View ────────────────────────────────────────────────

interface PlaylistListViewProps {
  playlists: Playlist[];
  onView: (id: number) => void;
  onDelete: (id: number) => void;
  onCreate: (name: string) => Promise<string | null>;
}

export default function PlaylistListView({ playlists, onView, onDelete, onCreate }: PlaylistListViewProps) {
  const [newName, setNewName] = useState('');
  const [creating, setCreating] = useState(false);
  const [validationError, setValidationError] = useState<string | null>(null);

  const handleCreate = async () => {
    const trimmed = newName.trim();
    if (!trimmed) {
      setValidationError('Playlist name cannot be empty.');
      return;
    }

    setCreating(true);
    setValidationError(null);
    const errorMsg = await onCreate(trimmed);
    if (errorMsg) {
      setValidationError(errorMsg);
    } else {
      setNewName('');
    }
    setCreating(false);
  };

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter') {
      handleCreate();
    }
  };

  return (
    <>
      <div className="playlist-manager__create-form">
        <div className="playlist-manager__create-input-group">
          <input
            className={`playlist-manager__input${validationError ? ' playlist-manager__input--error' : ''}`}
            type="text"
            placeholder="New playlist name…"
            value={newName}
            onChange={(e) => {
              setNewName(e.target.value);
              if (validationError) setValidationError(null);
            }}
            onKeyDown={handleKeyDown}
            aria-label="New playlist name"
          />
          {validationError && (
            <p className="playlist-manager__validation-error" role="alert">
              {validationError}
            </p>
          )}
        </div>
        <button
          className="playlist-manager__create-btn"
          onClick={handleCreate}
          disabled={creating}
          type="button"
        >
          {creating ? 'Creating…' : 'Create Playlist'}
        </button>
      </div>

      {playlists.length === 0 ? (
        <p className="playlist-manager__empty">No playlists yet. Create one above.</p>
      ) : (
        <ul className="playlist-manager__list">
          {playlists.map((pl, idx) => (
            <li
              key={pl.id}
              className="playlist-manager__item slide-up"
              style={{ animationDelay: `${idx * 0.05}s` }}
            >
              <div className="playlist-manager__item-info">
                <span className="playlist-manager__item-name">{pl.name}</span>
                <span className="playlist-manager__item-count">
                  {pl.tutorials.length} {pl.tutorials.length === 1 ? 'tutorial' : 'tutorials'}
                </span>
              </div>
              <div className="playlist-manager__item-actions">
                <button
                  className="playlist-manager__btn playlist-manager__btn--primary"
                  onClick={() => onView(pl.id)}
                  type="button"
                >
                  View
                </button>
                <button
                  className="playlist-manager__btn playlist-manager__btn--delete"
                  onClick={() => onDelete(pl.id)}
                  type="button"
                >
                  Delete
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </>
  );
}

