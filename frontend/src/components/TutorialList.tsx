import { useNavigate } from 'react-router-dom';
import type { SortDirection } from './FilterBar';

/** One row of the library: a tutorial, optionally with a search relevance score. */
export interface TutorialRow {
  id: string;
  name: string;
  /** Shown in brackets after the name (e.g. the song title found by search). */
  subtitle?: string;
  hasSubtitle: boolean;
  hasTablature: boolean;
  level: string;
  relevanceScore?: number;
}

interface TutorialListProps {
  rows: TutorialRow[];
  showRelevance?: boolean;
  /** When given, the Name header becomes a sort toggle. */
  sortDirection?: SortDirection;
  onToggleSort?: () => void;
}

export function difficultyClass(level: string): string {
  switch (level.toLowerCase()) {
    case 'beginner':
      return 'level-beginner';
    case 'intermediate':
      return 'level-intermediate';
    case 'advanced':
      return 'level-advanced';
    default:
      return 'level-unknown';
  }
}

function LevelBadge({ level }: { level: string }) {
  return level ? (
    <span className={`level-badge ${difficultyClass(level)}`}>{level}</span>
  ) : (
    <span className="level-badge level-unknown">—</span>
  );
}

function Availability({ available, what, labelled = true }: {
  available: boolean;
  what: 'Subtitles' | 'Tablature';
  /** Cards print the label next to the badge, so only the table needs aria-label. */
  labelled?: boolean;
}) {
  const label = available ? `${what} available` : `No ${what.toLowerCase()}`;
  return (
    <span
      className={`badge ${available ? 'badge-available' : 'badge-unavailable'}`}
      title={label}
      aria-label={labelled ? label : undefined}
    >
      {available ? '✓' : '✗'}
    </span>
  );
}

const percent = (score: number) => `${Math.round(score * 100)}%`;

/** The library as a table on wide screens and as cards on narrow ones. */
export default function TutorialList({ rows, showRelevance, sortDirection, onToggleSort }: TutorialListProps) {
  const navigate = useNavigate();

  function open(id: string) {
    navigate(`/tutorials/${encodeURIComponent(id)}`);
  }

  function onKeyDown(e: React.KeyboardEvent, id: string) {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      open(id);
    }
  }

  const rowProps = (row: TutorialRow) => ({
    onClick: () => open(row.id),
    onKeyDown: (e: React.KeyboardEvent) => onKeyDown(e, row.id),
    tabIndex: 0,
    role: 'link' as const,
    'aria-label': `View tutorial: ${row.name}`,
  });

  return (
    <>
      <div className="song-library__table-wrapper">
        <table className="tutorial-table">
          <thead>
            <tr>
              <th>
                {onToggleSort ? (
                  <span
                    className="sortable-header"
                    onClick={onToggleSort}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault();
                        onToggleSort();
                      }
                    }}
                    tabIndex={0}
                    role="button"
                    aria-label={`Sort by name ${sortDirection === 'asc' ? 'descending' : 'ascending'}`}
                  >
                    Name
                    <span className="sort-indicator" aria-hidden="true">
                      {sortDirection === 'asc' ? '▲' : '▼'}
                    </span>
                  </span>
                ) : (
                  'Name'
                )}
              </th>
              <th className="col-icon">Subtitles</th>
              <th className="col-icon">Tablature</th>
              <th className="col-level">Level</th>
              {showRelevance && <th className="col-score">Relevance</th>}
            </tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.id} {...rowProps(row)}>
                <td>
                  <span className="tutorial-name">
                    {row.name}
                    {row.subtitle && <span className="tutorial-name__subtitle"> ({row.subtitle})</span>}
                  </span>
                </td>
                <td className="col-icon"><Availability available={row.hasSubtitle} what="Subtitles" /></td>
                <td className="col-icon"><Availability available={row.hasTablature} what="Tablature" /></td>
                <td><LevelBadge level={row.level} /></td>
                {showRelevance && (
                  <td className="col-score">
                    <span className="relevance-score">{percent(row.relevanceScore ?? 0)}</span>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="tutorial-cards">
        {rows.map((row) => (
          <div key={row.id} className="tutorial-card" {...rowProps(row)}>
            <div className="tutorial-card__top">
              <span className="tutorial-card__name">{row.name}</span>
              <LevelBadge level={row.level} />
            </div>
            <div className="tutorial-card__bottom">
              <span className="tutorial-card__meta">
                <Availability available={row.hasSubtitle} what="Subtitles" labelled={false} /> Subtitles
              </span>
              <span className="tutorial-card__meta">
                <Availability available={row.hasTablature} what="Tablature" labelled={false} /> Tablature
              </span>
              {showRelevance && (
                <span className="tutorial-card__meta">
                  <span className="relevance-score">{percent(row.relevanceScore ?? 0)}</span> Match
                </span>
              )}
            </div>
          </div>
        ))}
      </div>
    </>
  );
}
