import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { createTutorialWithFiles, errorMessage } from '../services/api';
import { useAuth } from '../context/AuthContext';
import { keys } from '../hooks/queries';
import './AddTutorialModal.css';

interface AddTutorialModalProps {
  onClose: () => void;
  onSuccess: () => void;
}

const VIDEO_ACCEPT = '.mp4,.mkv,.webm,.avi,.mov,video/*';

/** Turns "Beginner Chords" into "beginner-chords". */
export function toTutorialId(text: string): string {
  return text.trim().toLowerCase().replace(/\s+/g, '-');
}

export default function AddTutorialModal({ onClose, onSuccess }: AddTutorialModalProps) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [tutorialId, setTutorialId] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [videoFile, setVideoFile] = useState<File | null>(null);
  const [pdfFile, setPdfFile] = useState<File | null>(null);
  const [validationError, setValidationError] = useState<string | null>(null);

  const upload = useMutation({
    mutationFn: (vars: { id: string; name?: string; video: File; pdf?: File }) =>
      createTutorialWithFiles(vars.id, vars.name, vars.video, vars.pdf),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: keys.tutorials }),
  });
  const loading = upload.isPending;

  if (!user) {
    return (
      <div className="add-tutorial-overlay" onClick={onClose}>
        <div className="add-tutorial-modal" onClick={(e) => e.stopPropagation()}>
          <div className="add-tutorial-modal__header">
            <h3>Add Tutorial</h3>
            <button className="add-tutorial-modal__close" onClick={onClose} aria-label="Close">&times;</button>
          </div>
          <div className="add-tutorial-modal__body">
            <p>You need to be signed in to add tutorials.</p>
            <div className="add-tutorial-modal__actions">
              <button className="btn btn--secondary" onClick={onClose}>Close</button>
            </div>
          </div>
        </div>
      </div>
    );
  }

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setValidationError(null);

    const id = toTutorialId(tutorialId || displayName);
    if (!id) {
      setValidationError('Tutorial ID is required');
      return;
    }
    if (!/^[a-zA-Z0-9_-]{1,100}$/.test(id)) {
      setValidationError('Tutorial ID can only contain letters, numbers, hyphens, and underscores');
      return;
    }
    if (!videoFile) {
      setValidationError('Please select a video file');
      return;
    }
    upload.mutate({ id, name: displayName.trim() || undefined, video: videoFile, pdf: pdfFile ?? undefined });
  }

  function handleDone() {
    onSuccess();
    onClose();
  }

  function handleOverlayClick(e: React.MouseEvent) {
    if (e.target === e.currentTarget && !loading) {
      onClose();
    }
  }

  const error = validationError ?? (upload.error ? errorMessage(upload.error, 'Failed to add tutorial') : null);

  return (
    <div className="add-tutorial-overlay" onClick={handleOverlayClick}>
      <div className="add-tutorial-modal" onClick={(e) => e.stopPropagation()}>
        <div className="add-tutorial-modal__header">
          <h3>Add Tutorial</h3>
          {!loading && (
            <button className="add-tutorial-modal__close" onClick={onClose} aria-label="Close">&times;</button>
          )}
        </div>

        <div className="add-tutorial-modal__body">
          {upload.isSuccess ? (
            <>
              <div className="add-tutorial-modal__success">✅ {upload.data.message}</div>
              <p>Tutorial "{upload.data.displayName}" has been added.</p>
              <p>
                Subtitles{upload.data.pdfUploaded ? ' and song details from the PDF' : ''} are being
                generated in the background; they will appear on the tutorial page when ready.
              </p>
              <div className="add-tutorial-modal__actions">
                <button className="btn btn--primary" onClick={handleDone}>
                  Done
                </button>
              </div>
            </>
          ) : (
            <form onSubmit={handleSubmit}>
              <div className="add-tutorial-modal__field">
                <label htmlFor="tutorial-display-name">Name</label>
                <input
                  id="tutorial-display-name"
                  type="text"
                  value={displayName}
                  onChange={(e) => setDisplayName(e.target.value)}
                  placeholder="e.g., Beginner Chords"
                  disabled={loading}
                />
              </div>

              <div className="add-tutorial-modal__field">
                <label htmlFor="tutorial-id">Tutorial ID</label>
                <input
                  id="tutorial-id"
                  type="text"
                  value={tutorialId}
                  onChange={(e) => setTutorialId(e.target.value)}
                  placeholder={toTutorialId(displayName) || 'e.g., beginner-chords'}
                  disabled={loading}
                />
                <p className="add-tutorial-modal__field-hint">
                  Used as the folder name. Defaults to the name with hyphens for spaces.
                </p>
              </div>

              <div className="add-tutorial-modal__field">
                <label htmlFor="tutorial-video">Video file * (mp4, mkv, webm, avi, mov)</label>
                <input
                  id="tutorial-video"
                  type="file"
                  accept={VIDEO_ACCEPT}
                  onChange={(e) => setVideoFile(e.target.files?.[0] || null)}
                  disabled={loading}
                />
              </div>

              <div className="add-tutorial-modal__field">
                <label htmlFor="tutorial-pdf">PDF file (tablature, lesson notes)</label>
                <input
                  id="tutorial-pdf"
                  type="file"
                  accept=".pdf,application/pdf"
                  onChange={(e) => setPdfFile(e.target.files?.[0] || null)}
                  disabled={loading}
                />
              </div>

              {error && <div className="add-tutorial-modal__error" role="alert">⚠️ {error}</div>}

              <div className="add-tutorial-modal__actions">
                <button type="button" className="btn btn--secondary" onClick={onClose} disabled={loading}>
                  Cancel
                </button>
                <button type="submit" className="btn btn--primary" disabled={loading}>
                  {loading ? 'Uploading…' : 'Add Tutorial'}
                </button>
              </div>
            </form>
          )}
        </div>
      </div>
    </div>
  );
}
