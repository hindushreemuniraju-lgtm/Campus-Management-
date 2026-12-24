import { useState, type ChangeEvent, type DragEvent } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  Loader2,
  UploadCloud,
} from 'lucide-react';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import type {
  ImportCommitResult,
  ImportPreviewSummary,
  ImportRowDto,
  PageResponse,
} from '../../types/auth';

export function AdminBulkImportPage() {
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<ImportPreviewSummary | null>(null);
  const [rowsPage, setRowsPage] = useState<PageResponse<ImportRowDto> | null>(null);
  const [commitResult, setCommitResult] = useState<ImportCommitResult | null>(null);
  const [errorSearch, setErrorSearch] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [confirming, setConfirming] = useState(false);

  async function handleFileUpload(file: File) {
    setSelectedFile(file);
    setError(null);
    setCommitResult(null);
    setLoadingPreview(true);
    try {
      const formData = new FormData();
      formData.append('file', file);
      const summary = await apiRequest<ImportPreviewSummary>('/admin/students/import/preview', {
        method: 'POST',
        body: formData,
      });
      setPreview(summary);
      const rows = await apiRequest<PageResponse<ImportRowDto>>(
        `/admin/students/import/${summary.batchId}/rows?page=0&size=20`,
      );
      setRowsPage(rows);
    } catch (err) {
      setPreview(null);
      setRowsPage(null);
      setError(err instanceof Error ? err.message : 'Upload validation failed.');
    } finally {
      setLoadingPreview(false);
    }
  }

  function onFileInputChange(e: ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (file) void handleFileUpload(file);
  }

  function onDrop(e: DragEvent<HTMLLabelElement>) {
    e.preventDefault();
    const file = e.dataTransfer.files?.[0];
    if (file) void handleFileUpload(file);
  }

  async function loadPage(page: number) {
    if (!preview) return;
    const rows = await apiRequest<PageResponse<ImportRowDto>>(
      `/admin/students/import/${preview.batchId}/rows?page=${page}&size=20`,
    );
    setRowsPage(rows);
  }

  async function handleConfirm() {
    if (!preview) return;
    setConfirming(true);
    setError(null);
    try {
      const res = await apiRequest<ImportCommitResult>(
        `/admin/students/import/${preview.batchId}/confirm`,
        { method: 'POST' },
      );
      setCommitResult(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Import confirmation failed.');
    } finally {
      setConfirming(false);
    }
  }

  const filteredRows = (rowsPage?.content ?? []).filter((r) => {
    if (!errorSearch.trim()) return true;
    const q = errorSearch.toLowerCase();
    return (
      r.usn.toLowerCase().includes(q) ||
      (r.errorMessage ?? '').toLowerCase().includes(q)
    );
  });

  return (
    <div className="mx-auto max-w-6xl px-4 py-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <Link to="/admin/dashboard" className="inline-flex items-center gap-1.5 text-xs font-semibold hover:underline" style={{ color: 'var(--brand-primary)' }}>
            <ArrowLeft className="h-3.5 w-3.5" /> Back to Admin Portal
          </Link>
          <h1 className="mt-1 text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
            Bulk Student Registration
          </h1>
        </div>

        <div className="flex flex-wrap gap-2">
          <a
            href={`${getApiBaseUrl()}/admin/students/import/template?format=csv`}
            className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold border"
            style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <Download className="h-3.5 w-3.5" /> CSV Template
          </a>
          <a
            href={`${getApiBaseUrl()}/admin/students/import/template?format=xlsx`}
            className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold border"
            style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <FileSpreadsheet className="h-3.5 w-3.5" /> Excel Template
          </a>
        </div>
      </div>

      {/* Drag & Drop Upload Box */}
      <label
        onDragOver={(e) => e.preventDefault()}
        onDrop={onDrop}
        className="bento-card p-8 flex flex-col items-center justify-center text-center cursor-pointer border-dashed border-2"
        style={{ borderColor: 'var(--brand-primary)' }}
      >
        <input
          type="file"
          accept=".csv,.xlsx"
          onChange={onFileInputChange}
          className="sr-only"
          aria-label="Upload student CSV or Excel file"
        />
        {loadingPreview ? (
          <Loader2 className="h-8 w-8 animate-spin" style={{ color: 'var(--brand-primary)' }} />
        ) : (
          <UploadCloud className="h-8 w-8" style={{ color: 'var(--brand-primary)' }} />
        )}
        <p className="mt-2 text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
          {selectedFile ? selectedFile.name : 'Drop a .csv or .xlsx file here, or click to browse'}
        </p>
        <p className="mt-1 text-xs" style={{ color: 'var(--text-secondary)' }}>
          Max 5 MB, up to 2,500 rows. Preview creates no accounts until confirmed.
        </p>
      </label>

      {error && (
        <div role="alert" className="rounded-xl p-4 text-sm flex items-center gap-2" style={{ backgroundColor: 'var(--status-error-soft)', color: 'var(--status-error)' }}>
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {commitResult && (
        <div role="status" className="rounded-xl p-4 text-sm flex items-center gap-2" style={{ backgroundColor: 'var(--status-success-soft)', color: 'var(--status-success)' }}>
          <CheckCircle2 className="h-4 w-4 shrink-0" />
          <span>
            Batch {commitResult.batchId} committed: {commitResult.importedCount} student accounts
            created in PENDING_ACTIVATION state.
          </span>
        </div>
      )}

      {preview && (
        <div className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Total Rows</p>
              <p className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>{preview.totalRows}</p>
            </div>
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Valid Rows</p>
              <p className="text-2xl font-bold" style={{ color: 'var(--status-success)' }}>{preview.validRows}</p>
            </div>
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Invalid Rows</p>
              <p className="text-2xl font-bold" style={{ color: preview.invalidRows > 0 ? 'var(--status-error)' : 'var(--text-primary)' }}>
                {preview.invalidRows}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <input
              type="search"
              value={errorSearch}
              onChange={(e) => setErrorSearch(e.target.value)}
              placeholder="Filter preview by USN or error..."
              className="rounded-xl px-3.5 py-2 text-sm border w-full sm:w-72"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
            <div className="flex items-center gap-2">
              {preview.invalidRows > 0 && (
                <a
                  href={`${getApiBaseUrl()}/admin/students/import/${preview.batchId}/errors.csv`}
                  className="rounded-xl px-4 py-2 text-xs font-semibold border"
                  style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}
                >
                  Download Errors CSV
                </a>
              )}
              <button
                type="button"
                disabled={preview.invalidRows > 0 || confirming || Boolean(commitResult)}
                onClick={() => void handleConfirm()}
                className="rounded-xl px-5 py-2 text-sm font-semibold text-white disabled:opacity-50"
                style={{ background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))' }}
              >
                {confirming ? 'Committing...' : 'Confirm & Import'}
              </button>
            </div>
          </div>

          <div className="bento-card overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                <tr>
                  <th className="p-3">Row</th>
                  <th className="p-3">USN</th>
                  <th className="p-3">Name</th>
                  <th className="p-3">Dept / Sem / Sec</th>
                  <th className="p-3">Status</th>
                </tr>
              </thead>
              <tbody>
                {filteredRows.map((r) => (
                  <tr key={r.rowNumber} className="border-b last:border-b-0" style={{ borderColor: 'var(--border-subtle)' }}>
                    <td className="p-3">{r.rowNumber}</td>
                    <td className="p-3 font-mono">{r.usn}</td>
                    <td className="p-3">{r.firstName} {r.lastName}</td>
                    <td className="p-3">{r.departmentCode} / {r.semesterNumber} / {r.sectionName}</td>
                    <td className="p-3">
                      {r.valid ? (
                        <span style={{ color: 'var(--status-success)' }}>Valid</span>
                      ) : (
                        <span style={{ color: 'var(--status-error)' }}>{r.errorMessage}</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {rowsPage && rowsPage.totalPages > 1 && (
            <div className="flex justify-end gap-2 text-xs">
              <button
                type="button"
                disabled={rowsPage.number === 0}
                onClick={() => void loadPage(rowsPage.number - 1)}
                className="rounded-lg px-3 py-1.5 border disabled:opacity-40"
              >
                Previous
              </button>
              <span className="py-1.5">
                Page {rowsPage.number + 1} of {rowsPage.totalPages}
              </span>
              <button
                type="button"
                disabled={rowsPage.number + 1 >= rowsPage.totalPages}
                onClick={() => void loadPage(rowsPage.number + 1)}
                className="rounded-lg px-3 py-1.5 border disabled:opacity-40"
              >
                Next
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
