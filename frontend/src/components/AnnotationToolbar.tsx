export type DrawingTool = 'text' | 'underline' | 'highlight' | 'drawing';

const TOOLS: { tool: DrawingTool; label: string; title: string; aria: string }[] = [
  { tool: 'text', label: '💬 Text', title: 'Text annotation', aria: 'Text annotation tool' },
  { tool: 'underline', label: '═ Underline', title: 'Underline', aria: 'Underline tool' },
  { tool: 'highlight', label: '🖍 Highlight', title: 'Highlight', aria: 'Highlight tool' },
  { tool: 'drawing', label: '✏️ Draw', title: 'Freehand drawing', aria: 'Freehand drawing tool' },
];

export const ANNOTATION_COLORS = ['#FFD700', '#FF6B6B', '#4FC3F7', '#81C784', '#FF8A65', '#CE93D8'];

interface AnnotationToolbarProps {
  activeTool: DrawingTool;
  onToolChange: (tool: DrawingTool) => void;
  activeColor: string;
  onColorChange: (color: string) => void;
  /** False when signed out: annotations are personal, so the tools are hidden. */
  canAnnotate: boolean;
  canDownload: boolean;
  downloading: boolean;
  onDownload: () => void;
}

export default function AnnotationToolbar({
  activeTool,
  onToolChange,
  activeColor,
  onColorChange,
  canAnnotate,
  canDownload,
  downloading,
  onDownload,
}: AnnotationToolbarProps) {
  if (!canAnnotate) {
    return (
      <div className="tablature-viewer__toolbar">
        <span className="tablature-viewer__hint">Sign in to add your own annotations.</span>
      </div>
    );
  }
  return (
    <div className="tablature-viewer__toolbar">
      <div className="tablature-viewer__tools">
        {TOOLS.map(({ tool, label, title, aria }) => (
          <button
            key={tool}
            className={`tablature-viewer__tool-btn${activeTool === tool ? ' tablature-viewer__tool-btn--active' : ''}`}
            onClick={() => onToolChange(tool)}
            title={title}
            aria-label={aria}
          >
            {label}
          </button>
        ))}
      </div>
      <div className="tablature-viewer__color-picker">
        {ANNOTATION_COLORS.map((c) => (
          <button
            key={c}
            className={`tablature-viewer__color-btn${activeColor === c ? ' tablature-viewer__color-btn--active' : ''}`}
            style={{ backgroundColor: c }}
            onClick={() => onColorChange(c)}
            aria-label={`Color ${c}`}
            title={`Color ${c}`}
          />
        ))}
      </div>
      <div className="tablature-viewer__actions">
        {canDownload && (
          <button
            className="tablature-viewer__download-btn"
            onClick={onDownload}
            disabled={downloading}
            aria-label="Download annotated PDF"
          >
            {downloading ? 'Downloading…' : '⬇ Download PDF'}
          </button>
        )}
      </div>
    </div>
  );
}
