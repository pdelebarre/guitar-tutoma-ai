import { PDFDocument, rgb, StandardFonts } from 'pdf-lib';
import type { Annotation, StrokePoint } from '../types';

/**
 * Draws the annotations onto a copy of the PDF and returns the new file's bytes.
 * Annotation coordinates are percentages of the page size, origin top-left.
 */
export async function addAnnotationsToPdf(
  pdfBytes: ArrayBuffer,
  annotations: Annotation[]
): Promise<Uint8Array> {
  const pdfDoc = await PDFDocument.load(pdfBytes);
    const font = await pdfDoc.embedFont(StandardFonts.Helvetica);
    const fontSize = 10;

    const pages = pdfDoc.getPages();

    for (const annotation of annotations) {
      const pageIndex = annotation.pageNumber - 1;
      if (pageIndex < 0 || pageIndex >= pages.length) continue;

      const page = pages[pageIndex];
      const { width: pageWidth, height: pageHeight } = page.getSize();

      if (annotation.type === 'text' && annotation.content) {
        // Convert percentage-based coordinates to absolute coordinates
        const absX = (annotation.x / 100) * pageWidth;
        const absY = pageHeight - (annotation.y / 100) * pageHeight;

        const text = annotation.content;
        const textWidth = font.widthOfTextAtSize(text, fontSize);
        const textHeight = fontSize;
        const padding = 4;

        page.drawRectangle({
          x: absX - padding,
          y: absY - textHeight - padding,
          width: textWidth + padding * 2,
          height: textHeight + padding * 2,
          color: rgb(1, 0.86, 0.39),
          opacity: 0.35,
          borderColor: rgb(1, 0.71, 0),
          borderWidth: 1,
          borderOpacity: 0.7,
        });

        page.drawText(text, {
          x: absX,
          y: absY - textHeight,
          size: fontSize,
          font,
          color: rgb(0, 0, 0),
        });
      } else if (annotation.strokeData) {
        const strokePoints: StrokePoint[] = JSON.parse(annotation.strokeData);
        if (strokePoints.length < 2) continue;

        const color = annotation.color || '#FFD700';
        const hex = color.replace('#', '');
        const r = parseInt(hex.substring(0, 2), 16) / 255;
        const g = parseInt(hex.substring(2, 4), 16) / 255;
        const b = parseInt(hex.substring(4, 6), 16) / 255;

        const absPoints = strokePoints.map((p) => ({
          x: (p.x / 100) * pageWidth,
          y: pageHeight - (p.y / 100) * pageHeight,
        }));

        if (annotation.type === 'highlight') {
          // Draw a semi-transparent highlight path
          for (let i = 0; i < absPoints.length - 1; i++) {
            const p1 = absPoints[i];
            const p2 = absPoints[i + 1];
            const thickness = 8;
            page.drawRectangle({
              x: Math.min(p1.x, p2.x),
              y: Math.min(p1.y, p2.y) - thickness / 2,
              width: Math.abs(p2.x - p1.x) || 2,
              height: thickness,
              color: rgb(r, g, b),
              opacity: 0.3,
            });
          }
        } else {
          // Underline or drawing: draw lines
          for (let i = 0; i < absPoints.length - 1; i++) {
            const p1 = absPoints[i];
            const p2 = absPoints[i + 1];
            const thickness = annotation.type === 'underline' ? 3 : 2;
            page.drawLine({
              start: p1,
              end: p2,
              thickness,
              color: rgb(r, g, b),
              opacity: annotation.type === 'underline' ? 0.8 : 0.9,
            });
          }
        }
      }
    }

    return pdfDoc.save();
}
