import { useMemo, useState } from 'react';
import FilterBar from '../components/FilterBar';
import AddTutorialModal from '../components/AddTutorialModal';
import TutorialList from '../components/TutorialList';
import type { TutorialRow } from '../components/TutorialList';
import type { DifficultyFilter, SortDirection } from '../components/FilterBar';
import { useAuth } from '../context/AuthContext';
import { useMyPreferences, useSemanticSearch, useTutorials } from '../hooks/queries';
import './SongLibrary.css';

function SkeletonRows() {
  return (
    <div className="song-library__skeleton" aria-hidden="true">
      {Array.from({ length: 5 }).map((_, i) => (
        <div key={i} className="song-library__skeleton-row">
          <div className="skeleton song-library__skeleton-name" />
          <div className="skeleton song-library__skeleton-icon" />
          <div className="skeleton song-library__skeleton-icon" />
          <div className="skeleton song-library__skeleton-level" />
        </div>
      ))}
    </div>
  );
}

export default function SongLibrary() {
  const { user } = useAuth();
  const tutorialsQuery = useTutorials();
  const preferencesQuery = useMyPreferences();
  const [difficultyFilter, setDifficultyFilter] = useState<DifficultyFilter>('All');
  const [sortDirection, setSortDirection] = useState<SortDirection>('asc');
  const [searchQuery, setSearchQuery] = useState('');
  const [showAddModal, setShowAddModal] = useState(false);
  const search = useSemanticSearch(searchQuery);

  const tutorials = useMemo(() => tutorialsQuery.data ?? [], [tutorialsQuery.data]);
  const preferences = useMemo(() => preferencesQuery.data ?? {}, [preferencesQuery.data]);
  const levelOf = (id: string) => preferences[id]?.difficultyLevel || '';

  const libraryRows: TutorialRow[] = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    return tutorials
      .filter((t) => !query || t.name.toLowerCase().includes(query))
      .filter((t) =>
        difficultyFilter === 'All' ||
        preferences[t.id]?.difficultyLevel?.toLowerCase() === difficultyFilter.toLowerCase())
      .sort((a, b) => (sortDirection === 'asc' ? 1 : -1) * a.name.localeCompare(b.name))
      .map((t) => ({
        id: t.id,
        name: t.name,
        hasSubtitle: t.hasSubtitle,
        hasTablature: t.hasTablature,
        level: preferences[t.id]?.difficultyLevel || '',
      }));
  }, [tutorials, preferences, difficultyFilter, sortDirection, searchQuery]);

  const searchResults = searchQuery.trim() ? search.data?.results ?? [] : [];
  const isSemanticMode = searchResults.length > 0;
  const searchRows: TutorialRow[] = searchResults.map((r) => ({
    id: r.tutorialId,
    name: r.title || r.name,
    subtitle: r.title && r.title !== r.name ? r.name : undefined,
    hasSubtitle: r.hasSubtitle,
    hasTablature: r.hasTablature,
    level: r.difficulty || levelOf(r.tutorialId),
    relevanceScore: r.relevanceScore,
  }));

  const header = (
    <div className="song-library__header">
      <h2>Song Library</h2>
      {user && tutorialsQuery.isSuccess && (
        <button className="btn btn--primary" onClick={() => setShowAddModal(true)}>
          + Add Tutorial
        </button>
      )}
    </div>
  );

  const modal = showAddModal && (
    <AddTutorialModal onClose={() => setShowAddModal(false)} onSuccess={() => setShowAddModal(false)} />
  );

  if (tutorialsQuery.isPending) {
    return (
      <div className="song-library page">
        {header}
        <SkeletonRows />
      </div>
    );
  }

  if (tutorialsQuery.isError) {
    return (
      <div className="song-library page">
        {header}
        <div className="song-library__error" role="alert">
          <span className="song-library__error-icon">⚠️</span>
          <p>Failed to load tutorials. Please try again later.</p>
          <button className="btn btn--primary" onClick={() => tutorialsQuery.refetch()} type="button">
            Try Again
          </button>
        </div>
      </div>
    );
  }

  if (tutorials.length === 0) {
    return (
      <div className="song-library page">
        {header}
        <div className="song-library__empty">
          <span className="song-library__empty-icon">🎵</span>
          <p>No tutorials available</p>
        </div>
        {modal}
      </div>
    );
  }

  return (
    <div className="song-library page">
      {header}

      <FilterBar
        selectedDifficulty={difficultyFilter}
        onDifficultyChange={setDifficultyFilter}
        searchQuery={searchQuery}
        onSearchChange={setSearchQuery}
        totalCount={tutorials.length}
        filteredCount={isSemanticMode ? searchRows.length : libraryRows.length}
      />

      {search.isFetching && (
        <div className="song-library__semantic-status">
          <span className="song-library__semantic-spinner" aria-hidden="true" />
          Searching across tutorials…
        </div>
      )}
      {search.isError && (
        <div className="song-library__semantic-error" role="alert">
          ⚠️ Semantic search unavailable. Try again later.
        </div>
      )}

      {isSemanticMode ? (
        <>
          <div className="song-library__semantic-info">
            <span className="song-library__semantic-badge">AI Search</span>
            Results ranked by relevance
          </div>
          <TutorialList rows={searchRows} showRelevance />
        </>
      ) : libraryRows.length === 0 ? (
        <div className="song-library__empty">
          <span className="song-library__empty-icon">🔍</span>
          <p>No tutorials match your search or filter</p>
        </div>
      ) : (
        <TutorialList
          rows={libraryRows}
          sortDirection={sortDirection}
          onToggleSort={() => setSortDirection((d) => (d === 'asc' ? 'desc' : 'asc'))}
        />
      )}

      {modal}
    </div>
  );
}
