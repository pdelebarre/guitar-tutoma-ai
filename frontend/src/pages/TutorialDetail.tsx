import { useEffect, useState, useRef } from 'react';
import { useParams, Link } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { uploadTutorialFiles, retryJob, errorMessage } from '../services/api';
import VideoPlayer from '../components/VideoPlayer';
import TablatureViewer from '../components/TablatureViewer';
import CommentPanel from '../components/CommentPanel';
import PreferencePanel from '../components/PreferencePanel';
import MetadataTable from '../components/MetadataTable';
import { useAuth } from '../context/AuthContext';
import { keys, useJobs, useMetadata, useTutorial } from '../hooks/queries';
import type { JobType, ProcessingStatus } from '../types';
import './TutorialDetail.css';

const STATUS_TEXT: Partial<Record<ProcessingStatus, string>> = {
  PENDING: 'Queued…',
  RUNNING: 'Extracting song details from the PDF…',
  FAILED: 'Extraction failed.',
};

export default function TutorialDetail() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const tutorialQuery = useTutorial(id);
  const tutorial = tutorialQuery.data ?? null;
  const loading = tutorialQuery.isPending && !!id;
  const error = !id
    ? 'No tutorial ID provided.'
    : tutorialQuery.isError
      ? 'Tutorial not found or failed to load.'
      : null;
  const [videoFloating, setVideoFloating] = useState(false);
  const [activeSection, setActiveSection] = useState<string>('video');
  const fileInputRef = useRef<HTMLInputElement>(null);

  const metadataQuery = useMetadata(id ?? '', tutorial?.metadataStatus);
  const metadata = metadataQuery.data ?? null;
  // A disabled query stays "pending" forever; only show loading while it really fetches.
  const metadataLoading = metadataQuery.isLoading;
  const anyFailed = tutorial?.metadataStatus === 'FAILED' || tutorial?.subtitleStatus === 'FAILED';
  const jobsQuery = useJobs(id ?? '', !!id && anyFailed);
  const lastError = (type: JobType) =>
    jobsQuery.data?.find((j) => j.type === type)?.errorMessage ?? null;
  const metadataError = metadataQuery.isError ? 'Failed to load metadata.' : null;

  const refreshTutorial = () => queryClient.invalidateQueries({ queryKey: keys.tutorial(id ?? '') });

  const uploadPdf = useMutation({
    mutationFn: (file: File) => uploadTutorialFiles(id!, undefined, file),
    onSuccess: refreshTutorial,
  });
  const retry = useMutation({
    mutationFn: (type: JobType) => retryJob(id!, type),
    onSuccess: refreshTutorial,
  });
  const [uploadError, setUploadError] = useState<string | null>(null);
  const uploading = uploadPdf.isPending;

  // Track which section is visible for the sticky sub-nav
  useEffect(() => {
    const sectionIds = [
      'section-video',
      'section-tablature',
      'section-metadata',
      'section-comments',
      'section-preferences',
    ];

    const handleScroll = () => {
      const scrollPos = window.scrollY + 120; // offset for sticky nav height
      let current = 'section-video';

      for (const sectionId of sectionIds) {
        const el = document.getElementById(sectionId);
        if (el && el.offsetTop <= scrollPos) {
          current = sectionId;
        }
      }

      setActiveSection(current);
    };

    window.addEventListener('scroll', handleScroll, { passive: true });
    handleScroll();

    return () => window.removeEventListener('scroll', handleScroll);
  }, [tutorial]);

  function handleFileUpload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file || !id) return;

    if (file.type !== 'application/pdf' && !file.name.toLowerCase().endsWith('.pdf')) {
      setUploadError('Please select a PDF file.');
      return;
    }
    setUploadError(null);
    uploadPdf.mutate(file, {
      onError: (err) => setUploadError(errorMessage(err, 'Failed to upload PDF. Please try again.')),
      onSettled: () => {
        // Reset file input so the same file can be re-selected
        if (fileInputRef.current) fileInputRef.current.value = '';
      },
    });
  }

  if (loading) {
    return (
      <div className="tutorial-detail page">
        <nav className="tutorial-detail__breadcrumbs">
          <Link to="/" className="tutorial-detail__breadcrumb-link">Library</Link>
          <span className="tutorial-detail__breadcrumb-sep" aria-hidden="true">›</span>
          <span className="tutorial-detail__breadcrumb-current">Loading…</span>
        </nav>
        <div className="tutorial-detail__loading" role="status">
          <div className="tutorial-detail__loading-skeleton">
            <div className="skeleton tutorial-detail__skeleton-title" />
            <div className="skeleton tutorial-detail__skeleton-video" />
            <div className="skeleton tutorial-detail__skeleton-text" />
          </div>
        </div>
      </div>
    );
  }

  if (error || !tutorial) {
    return (
      <div className="tutorial-detail page">
        <nav className="tutorial-detail__breadcrumbs">
          <Link to="/" className="tutorial-detail__breadcrumb-link">Library</Link>
          <span className="tutorial-detail__breadcrumb-sep" aria-hidden="true">›</span>
          <span className="tutorial-detail__breadcrumb-current">Error</span>
        </nav>
        <div className="tutorial-detail__error" role="alert">
          ⚠️ {error || 'Tutorial not found.'}
        </div>
      </div>
    );
  }

  const videoSectionClass = tutorial.hasTablature
    ? `tutorial-detail__section tutorial-detail__video-section${videoFloating ? ' tutorial-detail__video-section--floating' : ''}`
    : 'tutorial-detail__section tutorial-detail__video-section';

  const tablatureSectionClass = tutorial.hasTablature
    ? `tutorial-detail__section tutorial-detail__tablature-section${videoFloating ? ' tutorial-detail__tablature-section--with-floating-video' : ''}`
    : '';

  const sections = [
    { id: 'section-video', label: 'Video' },
    ...(tutorial.hasTablature ? [{ id: 'section-tablature' as const, label: 'Tablature' as const }] : []),
    { id: 'section-metadata', label: 'Metadata' },
    { id: 'section-comments', label: 'Comments' },
    ...(user ? [{ id: 'section-preferences', label: 'Preferences' }] : []),
  ];

  function scrollToSection(sectionId: string) {
    const el = document.getElementById(sectionId);
    if (el) {
      const offset = 100; // account for sticky nav height
      window.scrollTo({ top: el.offsetTop - offset, behavior: 'smooth' });
    }
  }

  return (
    <div className="tutorial-detail page">
      <nav className="tutorial-detail__breadcrumbs">
        <Link to="/" className="tutorial-detail__breadcrumb-link">Library</Link>
        <span className="tutorial-detail__breadcrumb-sep" aria-hidden="true">›</span>
        <span className="tutorial-detail__breadcrumb-current">{tutorial.name}</span>
      </nav>

      <h2 className="tutorial-detail__title">{tutorial.name}</h2>

      {/* Sticky sub-navigation */}
      <nav className="tutorial-detail__sub-nav" aria-label="Section navigation">
        {sections.map((s) => (
          <button
            key={s.id}
            className={`tutorial-detail__sub-nav-link${activeSection === s.id ? ' tutorial-detail__sub-nav-link--active' : ''}`}
            onClick={() => scrollToSection(s.id)}
          >
            {s.label}
          </button>
        ))}
      </nav>

      <div className="tutorial-detail__content">
        <section id="section-video" className={videoSectionClass}>
          <div className="tutorial-detail__section-header">
            <h3 className="tutorial-detail__section-title">Video</h3>
            {tutorial.subtitleStatus === 'READY' && (
              <span className="tutorial-detail__section-badge">Subtitles available</span>
            )}
            {tutorial.hasTablature && (
              <button
                className="tutorial-detail__float-toggle"
                onClick={() => setVideoFloating((prev) => !prev)}
                aria-label={videoFloating ? 'Dock video' : 'Float video over tablature'}
                title={videoFloating ? 'Dock video' : 'Float video over tablature'}
              >
                {videoFloating ? '📌 Dock' : '📺 Float'}
              </button>
            )}
          </div>
          <VideoPlayer tutorialId={tutorial.id} hasSubtitle={tutorial.hasSubtitle} />
          {tutorial.subtitleStatus === 'FAILED' && (
            <p className="tutorial-detail__metadata-error" role="status">
              Subtitle generation failed.
              {lastError('SUBTITLES') && (
                <span className="tutorial-detail__job-error"> {lastError('SUBTITLES')}</span>
              )}
              {user && (
                <>
                  {' '}
                  <button
                    className="btn btn--secondary"
                    onClick={() => retry.mutate('SUBTITLES')}
                    disabled={retry.isPending}
                  >
                    Retry
                  </button>
                </>
              )}
            </p>
          )}
        </section>

        {tutorial.hasTablature && (
          <section id="section-tablature" className={tablatureSectionClass}>
            <div className="tutorial-detail__section-header">
              <h3 className="tutorial-detail__section-title">Tablature</h3>
            </div>
            <TablatureViewer
              tutorialId={tutorial.id}
              hasTablature={tutorial.hasTablature}
            />
          </section>
        )}

        {/* Metadata section: PDF upload + extracted metadata display */}
        <section id="section-metadata" className="tutorial-detail__section tutorial-detail__metadata-section">
          <div className="tutorial-detail__section-header">
            <h3 className="tutorial-detail__section-title">PDF Metadata</h3>
          </div>

          {user && (
            <div className="tutorial-detail__pdf-upload">
              <p className="tutorial-detail__pdf-upload-description">
                {tutorial.hasTablature ? 'Replace the' : 'Upload a'} PDF tutorial (tablature, lesson notes, etc.)
                to extract song details (title, tuning, key, difficulty…) automatically.
              </p>
              <div className="tutorial-detail__pdf-upload-controls">
                <input
                  ref={fileInputRef}
                  type="file"
                  accept=".pdf,application/pdf"
                  onChange={handleFileUpload}
                  disabled={uploading}
                  className="tutorial-detail__pdf-input"
                  id="pdf-upload-input"
                />
                <label htmlFor="pdf-upload-input" className="btn btn--secondary">
                  {uploading ? 'Uploading…' : 'Choose PDF'}
                </label>
              </div>
              {uploadError && (
                <p className="tutorial-detail__upload-error" role="alert">
                  ⚠️ {uploadError}
                </p>
              )}
            </div>
          )}

          {tutorial.metadataStatus && STATUS_TEXT[tutorial.metadataStatus] && (
            <p className="tutorial-detail__metadata-loading" role="status">
              {STATUS_TEXT[tutorial.metadataStatus]}
              {tutorial.metadataStatus === 'FAILED' && lastError('METADATA') && (
                <span className="tutorial-detail__job-error"> {lastError('METADATA')}</span>
              )}
              {tutorial.metadataStatus === 'FAILED' && user && tutorial.hasTablature && (
                <>
                  {' '}
                  <button
                    className="btn btn--secondary"
                    onClick={() => retry.mutate('METADATA')}
                    disabled={retry.isPending}
                  >
                    Retry
                  </button>
                </>
              )}
            </p>
          )}

          <div className="tutorial-detail__metadata-display">
            {metadataLoading && (
              <p className="tutorial-detail__metadata-loading">Loading metadata…</p>
            )}
            {metadataError && (
              <p className="tutorial-detail__metadata-error" role="alert">
                ⚠️ {metadataError}
              </p>
            )}
            {!metadataLoading && !metadataError && metadata && <MetadataTable metadata={metadata} />}
            {!metadataLoading && !metadataError && !metadata && (
              <p className="tutorial-detail__metadata-empty">
                No metadata extracted yet.{user && ' Upload a PDF above to get started.'}
              </p>
            )}
          </div>
        </section>

        <section id="section-comments" className="tutorial-detail__section tutorial-detail__comments-section">
          <CommentPanel tutorialId={tutorial.id} />
        </section>

        {user && (
          <section id="section-preferences" className="tutorial-detail__section tutorial-detail__preferences-section">
            <PreferencePanel tutorialId={tutorial.id} />
          </section>
        )}
      </div>
    </div>
  );
}
