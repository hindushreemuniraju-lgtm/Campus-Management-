import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, Download, FileSpreadsheet, Upload } from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { TEACHER_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { useAuth } from '../../context/authContextValue';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import type { AssessmentDetailDto, MarksUploadPreviewDto } from '../../types/examination';

export function TeacherMarksUploadPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const navigate = useNavigate();

  const [file, setFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<MarksUploadPreviewDto | null>(null);
  const [uploading, setUploading] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handlePreview = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!id || !file) return;
    setUploading(true);
    setError(null);
    try {
      const formData = new FormData();
      formData.append('file', file);
      const res = await apiRequest<MarksUploadPreviewDto>(`/teacher/assessments/${id}/import/preview`, {
        method: 'POST',
        body: formData,
      });
      setPreview(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to validate uploaded marks file.');
    } finally {
      setUploading(false);
    }
  };

  const handleConfirm = async () => {
    if (!id || !preview) return;
    setConfirming(true);
    setError(null);
    try {
      await apiRequest<AssessmentDetailDto>(
        `/teacher/assessments/${id}/import/confirm?batchId=${preview.batchId}`,
        { method: 'POST' },
      );
      navigate(`/teacher/marks/assessment/${id}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to confirm marks upload.');
    } finally {
      setConfirming(false);
    }
  };

  return (
    <AuthenticatedShell
      roleTitle="Bulk Marks Upload"
      userTitle={user?.loginIdentifier ?? 'Lecturer'}
      navItems={TEACHER_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link to={`/teacher/marks/assessment/${id}`} className="inline-flex items-center gap-1.5 text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
            <ArrowLeft className="h-3.5 w-3.5" /> Back to Gradebook
          </Link>
          <div className="flex flex-wrap gap-2">
            <a
              href={`${getApiBaseUrl()}/teacher/assessments/${id}/import/template/csv`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> CSV Template
            </a>
            <a
              href={`${getApiBaseUrl()}/teacher/assessments/${id}/import/template/xlsx`}
              className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Download className="h-3.5 w-3.5" /> Excel Template
            </a>
          </div>
        </div>

        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>{error}</div>}

        <form onSubmit={(e) => void handlePreview(e)} className="bento-card p-6 space-y-4">
          <div className="flex items-center gap-2">
            <FileSpreadsheet className="h-5 w-5" style={{ color: 'var(--brand-primary)' }} />
            <h2 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
              Upload CSV or Excel (.xlsx) Marks
            </h2>
          </div>
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            Required headers: <code>usn</code>, <code>marks_obtained</code>, <code>result_status</code> (<code>SCORED</code> or <code>ABSENT</code>), <code>remarks</code>. Confirming saves marks as a draft; you must still explicitly publish them.
          </p>

          <div className="flex flex-wrap items-center gap-3">
            <input
              aria-label="Select marks spreadsheet"
              type="file"
              accept=".csv,.xlsx"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="text-xs"
            />
            <button
              type="submit"
              disabled={!file || uploading}
              className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
              style={{ backgroundColor: 'var(--brand-primary)' }}
            >
              <Upload className="h-3.5 w-3.5" /> {uploading ? 'Validating...' : 'Validate & Preview'}
            </button>
          </div>
        </form>

        {preview && (
          <div className="bento-card p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="text-sm font-bold" style={{ color: 'var(--text-primary)' }}>
                  Preview: {preview.originalFilename}
                </h3>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  Total: {preview.totalRows} · Valid: {preview.validRows} · Invalid: {preview.invalidRows}
                </p>
              </div>
              <button
                type="button"
                disabled={preview.invalidRows > 0 || preview.validRows === 0 || confirming}
                onClick={() => void handleConfirm()}
                className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-40"
                style={{ backgroundColor: 'var(--status-success)' }}
              >
                <CheckCircle2 className="h-3.5 w-3.5" /> {confirming ? 'Saving Draft...' : 'Confirm Draft Import'}
              </button>
            </div>

            <div className="space-y-2 max-h-96 overflow-y-auto">
              {preview.rows.map((r) => (
                <div
                  key={`${r.rowNumber}-${r.usn}`}
                  className="flex flex-wrap items-center justify-between gap-2 rounded-xl border p-2.5 text-xs"
                  style={{ borderColor: r.valid ? 'var(--border-subtle)' : 'var(--status-error)' }}
                >
                  <div>
                    <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                      Row {r.rowNumber}: {r.usn || '(blank)'} {r.studentName ? `— ${r.studentName}` : ''}
                    </span>
                    <span className="ml-2" style={{ color: 'var(--text-secondary)' }}>
                      {r.resultStatus ?? 'INVALID'} {r.rawMarks !== null ? `(${r.rawMarks})` : ''}
                    </span>
                  </div>
                  <span style={{ color: r.valid ? 'var(--status-success)' : 'var(--status-error)' }}>
                    {r.valid ? 'VALID' : r.errorMessage}
                  </span>
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
