import type { TutorialMetadata } from '../types';

/** Song details extracted from a tutorial's PDF. */
export default function MetadataTable({ metadata }: { metadata: TutorialMetadata }) {
  const rows: [string, React.ReactNode][] = [];
  if (metadata.title) rows.push(['Title', metadata.title]);
  if (metadata.tuning) rows.push(['Tuning', metadata.tuning]);
  if (metadata.musicalKey) rows.push(['Key', metadata.musicalKey]);
  if (metadata.difficulty) {
    rows.push([
      'Difficulty',
      <span className={`level-badge level-${metadata.difficulty.toLowerCase()}`}>{metadata.difficulty}</span>,
    ]);
  }
  if (metadata.techniques) {
    rows.push([
      'Techniques',
      metadata.techniques.split(',').map((t, i) => (
        <span key={i} className="tutorial-detail__technique-tag">
          {t.trim()}
        </span>
      )),
    ]);
  }
  if (metadata.genre) rows.push(['Genre', metadata.genre]);

  return (
    <table className="tutorial-detail__metadata-table">
      <tbody>
        {rows.map(([label, value]) => (
          <tr key={label}>
            <td className="tutorial-detail__metadata-label">{label}</td>
            <td className="tutorial-detail__metadata-value">{value}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
