import { useEffect, useState, useCallback, useRef } from 'react';
import { Document, Page, pdfjs } from 'react-pdf';
import { saveAs } from 'file-saver';
import 'react-pdf/dist/Page/TextLayer.css';
import 'react-pdf/dist/Page/AnnotationLayer.css';
import {
  getTablatureUrl,
  getAnnotations,
  createAnnotation,
  updateAnnotation,
  deleteAnnotation,
} from '../services/api';
import type { Annotation, StrokePoint } from '../types';
import { addAnnotationsToPdf } from '../utils/annotatedPdf';
import AnnotationToolbar from './AnnotationToolbar';
import type { DrawingTool } from './AnnotationToolbar';
import { useAuth } from '../context/AuthContext';
import './TablatureViewer.css';

pdfjs.GlobalWorkerOptions.workerSrc = new URL(
  'pdfjs-dist/build/pdf.worker.min.mjs',
  import.meta.url
).toString();

interface TablatureViewerProps {
  tutorialId: string;
  hasTablature: boolean;
}

export default function TablatureViewer({
  tutorialId,
  hasTablature,
}: TablatureViewerProps) {
  const { user } = useAuth();
  const canAnnotate = user !== null;
  const [numPages, setNumPages] = useState<number>(0);
  const [currentPage, setCurrentPage] = useState<number>(1);
  const [annotations, setAnnotations] = useState<Annotation[]>([]);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editText, setEditText] = useState('');
  const [loadError, setLoadError] = useState<string | null>(null);
  const [downloading, setDownloading] = useState(false);
  const [activeTool, setActiveTool] = useState<DrawingTool>('text');
  const [activeColor, setActiveColor] = useState('#FFD700');
  const [isDrawing, setIsDrawing] = useState(false);
  const [currentStroke, setCurrentStroke] = useState<StrokePoint[]>([]);
  const [textInput, setTextInput] = useState<{
    visible: boolean;
    x: number;
    y: number;
    pageNumber: number;
  }>({ visible: false, x: 0, y: 0, pageNumber: 0 });
  const textInputRef = useRef<HTMLInputElement>(null);
  const overlayRefs = useRef<Map<number, HTMLDivElement>>(new Map());
  const drawingPageRef = useRef<number | null>(null);

  const fetchAnnotations = useCallback(async () => {
    try {
      const data = await getAnnotations(tutorialId);
      setAnnotations(data);
    } catch {
      // Annotations may not exist yet; that's fine
    }
  }, [tutorialId]);

  // Annotations are private to each user, so there is nothing to show when signed out.
  useEffect(() => {
    if (hasTablature && canAnnotate) {
      fetchAnnotations();
    } else {
      setAnnotations([]);
    }
  }, [hasTablature, canAnnotate, fetchAnnotations]);

  function onDocumentLoadSuccess({ numPages: pages }: { numPages: number }) {
    setNumPages(pages);
    setLoadError(null);
  }

  function onDocumentLoadError(error: Error) {
    // Keep the real cause visible for troubleshooting (e.g. a worker served with the wrong MIME type)
    console.error('Failed to load tablature PDF:', error);
    setLoadError(`Failed to load tablature PDF${error?.message ? `: ${error.message}` : '.'}`);
  }

  // ── Drawing handlers ──────────────────────────────────────

  function getRelativePosition(
    e: React.MouseEvent<HTMLDivElement>,
    pageNumber: number
  ): StrokePoint | null {
    const overlay = overlayRefs.current.get(pageNumber);
    if (!overlay) return null;
    const rect = overlay.getBoundingClientRect();
    return {
      x: ((e.clientX - rect.left) / rect.width) * 100,
      y: ((e.clientY - rect.top) / rect.height) * 100,
    };
  }

  function handleMouseDown(
    e: React.MouseEvent<HTMLDivElement>,
    pageNumber: number
  ) {
    if (!canAnnotate) return;
    if (activeTool === 'text') {
      handleOverlayClick(e, pageNumber);
      return;
    }

    const point = getRelativePosition(e, pageNumber);
    if (!point) return;

    setIsDrawing(true);
    drawingPageRef.current = pageNumber;
    setCurrentStroke([point]);
  }

  function handleMouseMove(
    e: React.MouseEvent<HTMLDivElement>,
    pageNumber: number
  ) {
    if (!isDrawing || drawingPageRef.current !== pageNumber) return;

    const point = getRelativePosition(e, pageNumber);
    if (!point) return;

    setCurrentStroke((prev) => [...prev, point]);
  }

  async function handleMouseUp(
    _e: React.MouseEvent<HTMLDivElement>,
    pageNumber: number
  ) {
    if (!isDrawing || drawingPageRef.current !== pageNumber) return;
    setIsDrawing(false);
    drawingPageRef.current = null;

    const stroke = currentStroke;
    setCurrentStroke([]);

    if (stroke.length < 2) return;

    // Calculate bounding box from stroke points
    const xs = stroke.map((p) => p.x);
    const ys = stroke.map((p) => p.y);
    const minX = Math.min(...xs);
    const minY = Math.min(...ys);
    const maxX = Math.max(...xs);
    const maxY = Math.max(...ys);

    try {
      const newAnnotation = await createAnnotation(tutorialId, {
        pageNumber,
        x: minX,
        y: minY,
        width: maxX - minX || 1,
        height: maxY - minY || 1,
        content: '',
        type: activeTool,
        strokeData: JSON.stringify(stroke),
        color: activeColor,
      });
      setAnnotations((prev) => [...prev, newAnnotation]);
    } catch {
      // Silently fail; user can retry
    }
  }

  // ── Text annotation handler ────────────────────────────────

  function handleOverlayClick(
    e: React.MouseEvent<HTMLDivElement>,
    pageNumber: number
  ) {
    // Don't create annotation if clicking on an existing annotation
    if ((e.target as HTMLElement).closest('.tablature-viewer__annotation') ||
        (e.target as HTMLElement).closest('.tablature-viewer__drawing')) {
      return;
    }

    const overlay = overlayRefs.current.get(pageNumber);
    if (!overlay) return;

    const rect = overlay.getBoundingClientRect();
    const x = ((e.clientX - rect.left) / rect.width) * 100;
    const y = ((e.clientY - rect.top) / rect.height) * 100;

    // Show controlled text input instead of window.prompt()
    setTextInput({ visible: true, x, y, pageNumber });
    // Focus the input on next render
    setTimeout(() => textInputRef.current?.focus(), 0);
  }

  async function handleTextInputSubmit() {
    const inputEl = textInputRef.current;
    if (!inputEl) return;

    const content = inputEl.value.trim();
    if (!content) {
      setTextInput({ visible: false, x: 0, y: 0, pageNumber: 0 });
      return;
    }

    const { x, y, pageNumber } = textInput;

    try {
      const newAnnotation = await createAnnotation(tutorialId, {
        pageNumber,
        x,
        y,
        width: 15,
        height: 5,
        content,
        type: 'text',
        strokeData: null,
        color: null,
      });
      setAnnotations((prev) => [...prev, newAnnotation]);
    } catch {
      // Silently fail; user can retry
    }

    setTextInput({ visible: false, x: 0, y: 0, pageNumber: 0 });
  }

  function handleTextInputKeyDown(e: React.KeyboardEvent<HTMLInputElement>) {
    if (e.key === 'Enter') {
      e.preventDefault();
      handleTextInputSubmit();
    }
    if (e.key === 'Escape') {
      setTextInput({ visible: false, x: 0, y: 0, pageNumber: 0 });
    }
  }

  // ── Text annotation edit handlers ──────────────────────────

  function handleAnnotationClick(annotation: Annotation) {
    if (annotation.type !== 'text') return;
    setEditingId(annotation.id);
    setEditText(annotation.content);
  }

  async function handleEditSave(annotation: Annotation) {
    if (!editText.trim()) {
      setEditingId(null);
      return;
    }

    try {
      const updated = await updateAnnotation(tutorialId, annotation.id, {
        pageNumber: annotation.pageNumber,
        x: annotation.x,
        y: annotation.y,
        width: annotation.width,
        height: annotation.height,
        content: editText.trim(),
        type: annotation.type,
        strokeData: annotation.strokeData,
        color: annotation.color,
      });
      setAnnotations((prev) =>
        prev.map((a) => (a.id === annotation.id ? updated : a))
      );
    } catch {
      // Silently fail; user can retry
    }
    setEditingId(null);
  }

  function handleEditKeyDown(
    e: React.KeyboardEvent<HTMLTextAreaElement>,
    annotation: Annotation
  ) {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      handleEditSave(annotation);
    }
    if (e.key === 'Escape') {
      setEditingId(null);
    }
  }

  async function handleDelete(annotationId: number) {
    try {
      await deleteAnnotation(tutorialId, annotationId);
      setAnnotations((prev) => prev.filter((a) => a.id !== annotationId));
    } catch {
      // Silently fail; user can retry
    }
  }

  // ── Download annotated PDF ─────────────────────────────────

  async function handleDownloadAnnotatedPdf() {
    setDownloading(true);
    try {
      const response = await fetch(getTablatureUrl(tutorialId));
      if (!response.ok) {
        throw new Error('Failed to fetch PDF');
      }
      const modifiedPdfBytes = await addAnnotationsToPdf(await response.arrayBuffer(), annotations);
      const blob = new Blob([modifiedPdfBytes as BlobPart], { type: 'application/pdf' });
      saveAs(blob, `${tutorialId}-annotated.pdf`);
    } catch {
      // Download failed; user can retry
    } finally {
      setDownloading(false);
    }
  }

  // ── Render ─────────────────────────────────────────────────

  if (!hasTablature) {
    return (
      <div className="tablature-viewer">
        <div className="tablature-viewer__no-tablature">
          No tablature available
        </div>
      </div>
    );
  }

  const fileUrl = getTablatureUrl(tutorialId);

  return (
    <div className="tablature-viewer">
      <AnnotationToolbar
        activeTool={activeTool}
        onToolChange={setActiveTool}
        activeColor={activeColor}
        onColorChange={setActiveColor}
        canAnnotate={canAnnotate}
        canDownload={annotations.length > 0}
        downloading={downloading}
        onDownload={handleDownloadAnnotatedPdf}
      />

      <Document
        file={fileUrl}
        onLoadSuccess={onDocumentLoadSuccess}
        onLoadError={onDocumentLoadError}
        loading={
          <div className="tablature-viewer__loading" role="status">
            Loading tablature…
          </div>
        }
      >
        {loadError && (
          <div className="tablature-viewer__error" role="alert">
            {loadError}
          </div>
        )}
        {numPages > 0 && (
          <div className="tablature-viewer__page-wrapper">
            {(() => {
              const pageNumber = currentPage;
              const pageAnnotations = annotations.filter(
                (a) => a.pageNumber === pageNumber
              );

              return (
                <div key={pageNumber} className="tablature-viewer__page-container">
                  <Page
                    pageNumber={pageNumber}
                    width={undefined}
                    renderTextLayer={true}
                    renderAnnotationLayer={true}
                  />
                  <div
                    className={`tablature-viewer__overlay${activeTool !== 'text' ? ' tablature-viewer__overlay--drawing' : ''}`}
                    ref={(el) => {
                      if (el) {
                        overlayRefs.current.set(pageNumber, el);
                      } else {
                        overlayRefs.current.delete(pageNumber);
                      }
                    }}
                    onMouseDown={(e) => handleMouseDown(e, pageNumber)}
                    onMouseMove={(e) => handleMouseMove(e, pageNumber)}
                    onMouseUp={(e) => handleMouseUp(e, pageNumber)}
                    onMouseLeave={(e) => {
                      if (isDrawing && drawingPageRef.current === pageNumber) {
                        handleMouseUp(e, pageNumber);
                      }
                    }}
                    role="button"
                    tabIndex={0}
                    aria-label={`Annotation overlay for page ${pageNumber}`}
                  >
                    {/* Render existing drawing annotations */}
                    {pageAnnotations
                      .filter((a) => a.type !== 'text')
                      .map((annotation) => {
                        const strokePoints: StrokePoint[] = annotation.strokeData
                          ? JSON.parse(annotation.strokeData)
                          : [];
                        return (
                          <div
                            key={annotation.id}
                            className="tablature-viewer__drawing"
                            style={{
                              left: `${annotation.x}%`,
                              top: `${annotation.y}%`,
                              width: `${annotation.width}%`,
                              height: `${annotation.height}%`,
                            }}
                          >
                            <svg
                              className="tablature-viewer__drawing-svg"
                              viewBox={`0 0 100 100`}
                              preserveAspectRatio="none"
                            >
                              {annotation.type === 'highlight' ? (
                                strokePoints.map((_, i) => {
                                  if (i === 0) return null;
                                  const p1 = strokePoints[i - 1];
                                  const p2 = strokePoints[i];
                                  const relX1 = ((p1.x - annotation.x) / annotation.width) * 100;
                                  const relY1 = ((p1.y - annotation.y) / annotation.height) * 100;
                                  const relX2 = ((p2.x - annotation.x) / annotation.width) * 100;
                                  const relY2 = ((p2.y - annotation.y) / annotation.height) * 100;
                                  return (
                                    <line
                                      key={i}
                                      x1={relX1}
                                      y1={relY1}
                                      x2={relX2}
                                      y2={relY2}
                                      stroke={annotation.color || '#FFD700'}
                                      strokeWidth="6"
                                      strokeLinecap="round"
                                      opacity="0.4"
                                    />
                                  );
                                })
                              ) : (
                                strokePoints.map((_, i) => {
                                  if (i === 0) return null;
                                  const p1 = strokePoints[i - 1];
                                  const p2 = strokePoints[i];
                                  const relX1 = ((p1.x - annotation.x) / annotation.width) * 100;
                                  const relY1 = ((p1.y - annotation.y) / annotation.height) * 100;
                                  const relX2 = ((p2.x - annotation.x) / annotation.width) * 100;
                                  const relY2 = ((p2.y - annotation.y) / annotation.height) * 100;
                                  return (
                                    <line
                                      key={i}
                                      x1={relX1}
                                      y1={relY1}
                                      x2={relX2}
                                      y2={relY2}
                                      stroke={annotation.color || '#FFD700'}
                                      strokeWidth={annotation.type === 'underline' ? '3' : '2'}
                                      strokeLinecap="round"
                                      opacity="0.85"
                                    />
                                  );
                                })
                              )}
                            </svg>
                            <button
                              className="tablature-viewer__drawing-delete"
                              onClick={(e) => {
                                e.stopPropagation();
                                handleDelete(annotation.id);
                              }}
                              aria-label="Delete drawing"
                              title="Delete drawing"
                            >
                              ✕
                            </button>
                          </div>
                        );
                      })}

                    {/* Render current live stroke while drawing */}
                    {isDrawing && drawingPageRef.current === pageNumber && currentStroke.length > 1 && (
                      <div
                        className="tablature-viewer__drawing tablature-viewer__drawing--live"
                        style={{
                          left: `${Math.min(...currentStroke.map(p => p.x))}%`,
                          top: `${Math.min(...currentStroke.map(p => p.y))}%`,
                          width: `${Math.max(...currentStroke.map(p => p.x)) - Math.min(...currentStroke.map(p => p.x)) || 1}%`,
                          height: `${Math.max(...currentStroke.map(p => p.y)) - Math.min(...currentStroke.map(p => p.y)) || 1}%`,
                        }}
                      >
                        <svg
                          className="tablature-viewer__drawing-svg"
                          viewBox="0 0 100 100"
                          preserveAspectRatio="none"
                        >
                          {currentStroke.map((_, i) => {
                            if (i === 0) return null;
                            const p1 = currentStroke[i - 1];
                            const p2 = currentStroke[i];
                            const minX = Math.min(...currentStroke.map(p => p.x));
                            const minY = Math.min(...currentStroke.map(p => p.y));
                            const w = Math.max(...currentStroke.map(p => p.x)) - minX || 1;
                            const h = Math.max(...currentStroke.map(p => p.y)) - minY || 1;
                            const relX1 = ((p1.x - minX) / w) * 100;
                            const relY1 = ((p1.y - minY) / h) * 100;
                            const relX2 = ((p2.x - minX) / w) * 100;
                            const relY2 = ((p2.y - minY) / h) * 100;
                            return (
                              <line
                                key={i}
                                x1={relX1}
                                y1={relY1}
                                x2={relX2}
                                y2={relY2}
                                stroke={activeColor}
                                strokeWidth={activeTool === 'highlight' ? '6' : activeTool === 'underline' ? '3' : '2'}
                                strokeLinecap="round"
                                opacity={activeTool === 'highlight' ? '0.4' : '0.85'}
                              />
                            );
                          })}
                        </svg>
                      </div>
                    )}

                    {/* Render text input overlay for new annotations */}
                    {textInput.visible && textInput.pageNumber === pageNumber && (
                      <div
                        className="tablature-viewer__text-input-overlay"
                        style={{
                          left: `${textInput.x}%`,
                          top: `${textInput.y}%`,
                        }}
                      >
                        <input
                          ref={textInputRef}
                          className="tablature-viewer__text-input"
                          type="text"
                          placeholder="Enter annotation text..."
                          onKeyDown={handleTextInputKeyDown}
                          onBlur={handleTextInputSubmit}
                          aria-label="New annotation text"
                        />
                      </div>
                    )}

                    {/* Render existing text annotations */}
                    {pageAnnotations
                      .filter((a) => a.type === 'text')
                      .map((annotation) => (
                        <div
                          key={annotation.id}
                          className="tablature-viewer__annotation"
                          style={{
                            left: `${annotation.x}%`,
                            top: `${annotation.y}%`,
                            width: `${annotation.width}%`,
                            height: `${annotation.height}%`,
                          }}
                          onClick={(e) => {
                            e.stopPropagation();
                            handleAnnotationClick(annotation);
                          }}
                          role="button"
                          tabIndex={0}
                          aria-label={`Annotation: ${annotation.content}`}
                        >
                          {editingId === annotation.id ? (
                            <>
                              <textarea
                                className="tablature-viewer__edit-input"
                                value={editText}
                                onChange={(e) => setEditText(e.target.value)}
                                onKeyDown={(e) => handleEditKeyDown(e, annotation)}
                                onBlur={() => handleEditSave(annotation)}
                                autoFocus
                                aria-label="Edit annotation text"
                              />
                            </>
                          ) : (
                            <>
                              <span className="tablature-viewer__annotation-content">
                                {annotation.content}
                              </span>
                              <span className="tablature-viewer__annotation-actions">
                                <button
                                  className="tablature-viewer__annotation-btn tablature-viewer__annotation-btn--delete"
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    handleDelete(annotation.id);
                                  }}
                                  aria-label={`Delete annotation: ${annotation.content}`}
                                  title="Delete annotation"
                                >
                                  ✕
                                </button>
                              </span>
                            </>
                          )}
                        </div>
                      ))}
                  </div>
                </div>
              );
            })()}
          </div>
        )}
      </Document>

      {/* Page Navigation */}
      {numPages > 1 && (
        <nav className="tablature-viewer__page-nav" aria-label="Page navigation">
          <button
            className="tablature-viewer__page-nav-btn"
            onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
            disabled={currentPage <= 1}
            aria-label="Previous page"
          >
            ‹ Prev
          </button>
          <span className="tablature-viewer__page-nav-info">
            Page {currentPage} of {numPages}
          </span>
          <button
            className="tablature-viewer__page-nav-btn"
            onClick={() => setCurrentPage((p) => Math.min(numPages, p + 1))}
            disabled={currentPage >= numPages}
            aria-label="Next page"
          >
            Next ›
          </button>
        </nav>
      )}
    </div>
  );
}
