import type { PreviewBlock } from '../types/export';
import { request, requestBlob } from './client';

export type ExportFormat = 'pdf' | 'docx';

// Needs POST /api/export on the backend (Apache POI / OpenPDF).
export function exportResume(resumeText: string, format: ExportFormat) {
    return requestBlob('/export', { method: 'POST', json: { resumeText, format } });

}
export function previewResume(resumeText: String, signal?: AbortSignal): Promise<PreviewBlock[]> {
    return request<PreviewBlock[]>('/export/preview', { method: 'POST', json: { resumeText }, signal });
}

/** Plain-text version of the preview, with real bullets, for the Copy button. */
export function blocksToText(blocks: PreviewBlock[]): string {
    return blocks
        .map((b) => (b.kind === 'GAP' ? '' : b.kind === 'BULLET' ? `• ${b.text}` : b.text))
        .join('\n');
}