import { useCallback, useEffect, useState, type ChangeEvent, type DragEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  Loader2,
  Sparkles,
  UploadCloud,
} from 'lucide-react';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import type {
  ImportCommitResult,
  ImportPreviewSummary,
  ImportRowDto,
  PageResponse,
} from '../../types/auth';
import type { AutoAssignFacultyResultDto, TimetableFacultyContextDto } from '../../types/timetable';

type ImportMode = 'students' | 'faculty' | 'assignments';

interface FacultyRowDto {
  rowNumber: number;
  facultyId: string;
  firstName: string;
  lastName: string;
  email: string;
  mobileNumber: string;
  departmentCode: string;
  designation: string;
  joiningDate: string;
  status: string;
  valid: boolean;
  errorMessage: string;
}

interface FacultyPreviewSummary {
  batchId: string;
  filename: string;
  totalRecords: number;
  validRecords: number;
  duplicateRecords: number;
  invalidRecords: number;
  rows: FacultyRowDto[];
}

interface FacultyImportResult {
  batchId: string;
  totalRecords: number;
  successfulRegistrations: number;
  duplicateRecords: number;
  invalidRecords: number;
  failedRecords: number;
  activations: { facultyId: string; devActivationToken: string }[];
}

interface AssignmentRowDto {
  rowNumber: number;
  facultyId: string;
  subjectCode: string;
  academicYear: string;
  departmentCode: string;
  semesterNumber: number | null;
  sectionName: string;
  status: string;
  valid: boolean;
  errorMessage: string;
}

interface AssignmentPreviewSummary {
  batchId: string;
  filename: string;
  totalRecords: number;
  validRecords: number;
  duplicateRecords: number;
  invalidRecords: number;
  rows: AssignmentRowDto[];
}

interface AssignmentImportResult {
  batchId: string;
  totalRecords: number;
  successfulRegistrations: number;
  duplicateRecords: number;
  invalidRecords: number;
  failedRecords: number;
}

export function AdminBulkImportPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const initialModeParam = searchParams.get('mode');
  const importJobId = searchParams.get('importJobId');

  const [mode, setMode] = useState<ImportMode>(
    initialModeParam === 'faculty' || initialModeParam === 'assignments' ? initialModeParam : 'students',
  );
  const [selectedFile, setSelectedFile] = useState<File | null>(null);

  // Student import state (preserved)
  const [preview, setPreview] = useState<ImportPreviewSummary | null>(null);
  const [rowsPage, setRowsPage] = useState<PageResponse<ImportRowDto> | null>(null);
  const [commitResult, setCommitResult] = useState<ImportCommitResult | null>(null);

  // Faculty & Assignment import state
  const [facultyPreview, setFacultyPreview] = useState<FacultyPreviewSummary | null>(null);
  const [facultyResult, setFacultyResult] = useState<FacultyImportResult | null>(null);
  const [assignmentPreview, setAssignmentPreview] = useState<AssignmentPreviewSummary | null>(null);
  const [assignmentResult, setAssignmentResult] = useState<AssignmentImportResult | null>(null);
  const [revalidatedMessage, setRevalidatedMessage] = useState<string | null>(null);
  const [facultyContext, setFacultyContext] = useState<TimetableFacultyContextDto | null>(null);
  const [loadingContext, setLoadingContext] = useState(false);
  const [autoAssigning, setAutoAssigning] = useState(false);
  const [autoAssignResult, setAutoAssignResult] = useState<AutoAssignFacultyResultDto | null>(null);

  const [errorSearch, setErrorSearch] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [confirming, setConfirming] = useState(false);

  const loadFacultyContext = useCallback(async () => {
    if (!importJobId) return;
    setLoadingContext(true);
    try {
      const ctx = await apiRequest<TimetableFacultyContextDto>(
        `/admin/timetables/intelligent-import/jobs/${importJobId}/faculty-context`,
        { timeoutMs: 60000 },
      );
      setFacultyContext(ctx);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load linked timetable faculty context.');
    } finally {
      setLoadingContext(false);
    }
  }, [importJobId]);

  useEffect(() => {
    if (importJobId) {
      void loadFacultyContext();
    }
  }, [importJobId, loadFacultyContext]);

  function switchMode(nextMode: ImportMode) {
    setMode(nextMode);
    setSelectedFile(null);
    setPreview(null);
    setRowsPage(null);
    setCommitResult(null);
    setFacultyPreview(null);
    setFacultyResult(null);
    setAssignmentPreview(null);
    setAssignmentResult(null);
    setRevalidatedMessage(null);
    setError(null);
    setErrorSearch('');
  }

  async function handleFileUpload(file: File) {
    setSelectedFile(file);
    setError(null);
    setCommitResult(null);
    setFacultyResult(null);
    setAssignmentResult(null);
    setRevalidatedMessage(null);
    setLoadingPreview(true);
    try {
      const formData = new FormData();
      formData.append('file', file);
      if (mode === 'students') {
        const summary = await apiRequest<ImportPreviewSummary>('/admin/students/import/preview', {
          method: 'POST',
          body: formData,
        });
        setPreview(summary);
        const rows = await apiRequest<PageResponse<ImportRowDto>>(
          `/admin/students/import/${summary.batchId}/rows?page=0&size=20`,
        );
        setRowsPage(rows);
      } else if (mode === 'faculty') {
        const summary = await apiRequest<FacultyPreviewSummary>('/admin/teachers/import/preview', {
          method: 'POST',
          body: formData,
        });
        setFacultyPreview(summary);
      } else {
        const summary = await apiRequest<AssignmentPreviewSummary>('/admin/faculty-assignments/import/preview', {
          method: 'POST',
          body: formData,
        });
        setAssignmentPreview(summary);
      }
    } catch (err) {
      setPreview(null);
      setRowsPage(null);
      setFacultyPreview(null);
      setAssignmentPreview(null);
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

  async function runAutoAssignAndReturn(registeredSummary?: string) {
    if (!importJobId) return null;
    try {
      const autoRes = await apiRequest<AutoAssignFacultyResultDto>(
        `/admin/timetables/intelligent-import/jobs/${importJobId}/auto-assign-faculty`,
        { method: 'POST', timeoutMs: 60000 },
      );
      setAutoAssignResult(autoRes);
      const summaryMsg =
        `${registeredSummary ? `${registeredSummary} ` : ''}`
        + `Auto-assigned ${autoRes.assignmentsCreated} faculty–subject mapping(s) (${autoRes.assignmentsReused} reused, ${autoRes.aliasesCreated} alias(es)) and revalidated the timetable.`
        + (autoRes.ambiguousFaculty.length > 0 ? ` ${autoRes.ambiguousFaculty.length} ambiguous match(es) need review.` : '')
        + (autoRes.missingFaculty.length > 0 ? ` ${autoRes.missingFaculty.length} faculty still missing.` : '')
        + (autoRes.missingSubjectCodes.length > 0 ? ` Subjects not yet registered: ${autoRes.missingSubjectCodes.join(', ')}.` : '');
      setRevalidatedMessage(summaryMsg);
      return summaryMsg;
    } catch {
      try {
        await apiRequest(`/admin/timetables/intelligent-import/jobs/${importJobId}/revalidate`, {
          method: 'POST',
        });
        const fallback = `${registeredSummary ? `${registeredSummary} ` : ''}Linked intelligent timetable import job was automatically revalidated.`;
        setRevalidatedMessage(fallback);
        return fallback;
      } catch {
        return registeredSummary ?? null;
      }
    }
  }

  async function handleAutoAssignNow() {
    if (!importJobId) return;
    setAutoAssigning(true);
    setError(null);
    try {
      await runAutoAssignAndReturn();
      await loadFacultyContext();
    } finally {
      setAutoAssigning(false);
    }
  }

  async function handleConfirm() {
    setConfirming(true);
    setError(null);
    try {
      if (mode === 'students' && preview) {
        const res = await apiRequest<ImportCommitResult>(
          `/admin/students/import/${preview.batchId}/confirm`,
          { method: 'POST' },
        );
        setCommitResult(res);
      } else if (mode === 'faculty' && facultyPreview) {
        const res = await apiRequest<FacultyImportResult>(
          `/admin/teachers/import/${facultyPreview.batchId}/confirm`,
          { method: 'POST' },
        );
        setFacultyResult(res);
        if (importJobId) {
          const msg = await runAutoAssignAndReturn(
            `Registered ${res.successfulRegistrations} faculty account(s) (PENDING_ACTIVATION).`,
          );
          navigate(`/admin/timetable/upload?importJobId=${encodeURIComponent(importJobId)}`, {
            state: { autoImportMessage: msg },
          });
        }
      } else if (mode === 'assignments' && assignmentPreview) {
        const res = await apiRequest<AssignmentImportResult>(
          `/admin/faculty-assignments/import/${assignmentPreview.batchId}/confirm`,
          { method: 'POST' },
        );
        setAssignmentResult(res);
        if (importJobId) {
          const msg = await runAutoAssignAndReturn(
            `Imported ${res.successfulRegistrations} faculty–subject assignment(s).`,
          );
          navigate(`/admin/timetable/upload?importJobId=${encodeURIComponent(importJobId)}`, {
            state: { autoImportMessage: msg },
          });
        }
      }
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

  const filteredFacultyRows = (facultyPreview?.rows ?? []).filter((r) => {
    if (!errorSearch.trim()) return true;
    const q = errorSearch.toLowerCase();
    return (
      r.facultyId.toLowerCase().includes(q) ||
      r.email.toLowerCase().includes(q) ||
      (r.errorMessage ?? '').toLowerCase().includes(q)
    );
  });

  const filteredAssignmentRows = (assignmentPreview?.rows ?? []).filter((r) => {
    if (!errorSearch.trim()) return true;
    const q = errorSearch.toLowerCase();
    return (
      r.facultyId.toLowerCase().includes(q) ||
      r.subjectCode.toLowerCase().includes(q) ||
      (r.errorMessage ?? '').toLowerCase().includes(q)
    );
  });

  const templateBase =
    mode === 'students'
      ? '/admin/students/import/template'
      : mode === 'faculty'
        ? '/admin/teachers/import/template'
        : '/admin/faculty-assignments/import/template';

  const pageTitle =
    mode === 'students'
      ? 'Bulk Student Registration'
      : mode === 'faculty'
        ? 'Bulk Faculty Registration'
        : 'Bulk Faculty-Subject Assignments';

  return (
    <div className="mx-auto max-w-6xl px-4 py-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <Link to="/admin/dashboard" className="inline-flex items-center gap-1.5 text-xs font-semibold hover:underline" style={{ color: 'var(--brand-primary)' }}>
            <ArrowLeft className="h-3.5 w-3.5" /> Back to Admin Portal
          </Link>
          <h1 className="mt-1 text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
            {pageTitle}
          </h1>
        </div>

        <div className="flex flex-wrap gap-2">
          <a
            href={`${getApiBaseUrl()}${templateBase}?format=csv`}
            className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold border"
            style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <Download className="h-3.5 w-3.5" /> CSV Template
          </a>
          <a
            href={`${getApiBaseUrl()}${templateBase}?format=xlsx`}
            className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold border"
            style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <FileSpreadsheet className="h-3.5 w-3.5" /> Excel Template
          </a>
        </div>
      </div>

      {/* Mode Switcher */}
      <div className="flex flex-wrap gap-2">
        {(
          [
            { id: 'students', label: 'Students' },
            { id: 'faculty', label: 'Faculty Accounts' },
            { id: 'assignments', label: 'Faculty-Subject Assignments' },
          ] as const
        ).map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => switchMode(tab.id)}
            className="rounded-xl px-4 py-2 text-xs font-semibold border transition-colors"
            style={{
              backgroundColor: mode === tab.id ? 'var(--brand-primary)' : 'var(--bg-card)',
              borderColor: mode === tab.id ? 'var(--brand-primary)' : 'var(--border-subtle)',
              color: mode === tab.id ? '#ffffff' : 'var(--text-primary)',
            }}
          >
            {tab.label}
          </button>
        ))}
        {importJobId && (
          <Link
            to={`/admin/timetable/upload?importJobId=${encodeURIComponent(importJobId)}`}
            className="ml-auto inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold border"
            style={{ borderColor: 'var(--brand-primary)', color: 'var(--brand-primary)' }}
          >
            Return to Timetable Import
          </Link>
        )}
      </div>

      {/* Linked Timetable Import Context Panel */}
      {importJobId && (
        <div
          className="bento-card p-5 space-y-4 border"
          style={{ borderColor: 'var(--brand-primary)' }}
          data-testid="timetable-faculty-context"
        >
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <h2 className="text-sm font-bold" style={{ color: 'var(--text-primary)' }}>
                Linked Timetable Import Context
              </h2>
              {loadingContext ? (
                <p className="text-xs flex items-center gap-1.5 mt-1" style={{ color: 'var(--text-secondary)' }}>
                  <Loader2 className="h-3.5 w-3.5 animate-spin" /> Extracting unique faculty from grid and bottom legend...
                </p>
              ) : facultyContext ? (
                <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                  <strong>{facultyContext.originalFilename}</strong> · {facultyContext.academicYearLabel ?? '?'} ·{' '}
                  {facultyContext.departmentCode ?? '?'} · Sem {facultyContext.semesterNumber ?? '?'} · Sec{' '}
                  {facultyContext.sectionName ?? '?'} · Status: <strong>{facultyContext.jobStatus}</strong>
                </p>
              ) : (
                <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                  Job ID: <code>{importJobId}</code>
                </p>
              )}
            </div>
            <div className="flex flex-wrap gap-2">
              <a
                href={`${getApiBaseUrl()}/admin/timetables/intelligent-import/jobs/${encodeURIComponent(importJobId)}/missing-faculty-template?format=xlsx`}
                className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                <FileSpreadsheet className="h-3.5 w-3.5" /> Prefilled Missing Faculty Excel
              </a>
              <a
                href={`${getApiBaseUrl()}/admin/timetables/intelligent-import/jobs/${encodeURIComponent(importJobId)}/missing-faculty-template?format=csv`}
                className="inline-flex items-center gap-1.5 rounded-xl px-3 py-2 text-xs font-semibold border"
                style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <Download className="h-3.5 w-3.5" /> Missing Faculty CSV
              </a>
              {facultyContext && facultyContext.registeredCount > 0 && (
                <button
                  type="button"
                  disabled={autoAssigning}
                  onClick={() => void handleAutoAssignNow()}
                  className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white disabled:opacity-50"
                  style={{ backgroundColor: 'var(--status-success)' }}
                >
                  <Sparkles className="h-3.5 w-3.5" />
                  {autoAssigning ? 'Assigning...' : 'Auto-Assign Matched Faculty'}
                </button>
              )}
            </div>
          </div>

          {facultyContext && (
            <>
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                <div className="rounded-xl p-3 border" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                  <p style={{ color: 'var(--text-secondary)' }}>Unique Faculty</p>
                  <p className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>{facultyContext.totalUniqueFaculty}</p>
                </div>
                <div className="rounded-xl p-3 border" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                  <p style={{ color: 'var(--text-secondary)' }}>Already Registered</p>
                  <p className="text-lg font-bold" style={{ color: 'var(--status-success)' }}>{facultyContext.registeredCount}</p>
                </div>
                <div className="rounded-xl p-3 border" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                  <p style={{ color: 'var(--text-secondary)' }}>Missing (In Template)</p>
                  <p className="text-lg font-bold" style={{ color: facultyContext.missingCount > 0 ? 'var(--status-error)' : 'var(--text-primary)' }}>
                    {facultyContext.missingCount}
                  </p>
                </div>
                <div className="rounded-xl p-3 border" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                  <p style={{ color: 'var(--text-secondary)' }}>Ambiguous Matches</p>
                  <p className="text-lg font-bold" style={{ color: facultyContext.ambiguousCount > 0 ? 'var(--status-warning)' : 'var(--text-primary)' }}>
                    {facultyContext.ambiguousCount}
                  </p>
                </div>
              </div>

              <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                The prefilled Excel template includes <strong>only missing faculty</strong> with extracted names and department code. Unknown Faculty ID, email, mobile number, and designation are left blank for administrator verification and are never fabricated.
              </p>

              {facultyContext.faculty.length > 0 && (
                <div className="overflow-x-auto max-h-60 overflow-y-auto rounded-xl border" style={{ borderColor: 'var(--border-subtle)' }}>
                  <table className="w-full text-left text-xs">
                    <thead className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)', backgroundColor: 'var(--bg-main)' }}>
                      <tr>
                        <th className="p-2.5">Faculty (Grid + Legend)</th>
                        <th className="p-2.5">Subjects</th>
                        <th className="p-2.5">Matched Account</th>
                        <th className="p-2.5">Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {facultyContext.faculty.map((f) => (
                        <tr key={`${f.status}-${f.rawName}`} className="border-b last:border-b-0" style={{ borderColor: 'var(--border-subtle)' }}>
                          <td className="p-2.5">
                            <span className="font-medium" style={{ color: 'var(--text-primary)' }}>{f.rawName}</span>
                            {f.sourceTokens.length > 1 && (
                              <span className="ml-1.5 text-[10px]" style={{ color: 'var(--text-secondary)' }}>
                                ({f.sourceTokens.join(' / ')})
                              </span>
                            )}
                            {f.jointFaculty && (
                              <span className="ml-1.5 rounded px-1.5 py-0.5 text-[10px] font-semibold" style={{ border: '1px solid var(--border-subtle)', color: 'var(--brand-primary)' }}>
                                Joint
                              </span>
                            )}
                          </td>
                          <td className="p-2.5 font-mono text-[11px]">{f.subjectCodes.join(', ') || '—'}</td>
                          <td className="p-2.5">
                            {f.matchedFacultyId ? (
                              <span>
                                <strong>{f.matchedFacultyId}</strong> — {f.matchedFullName}
                                {f.missingSubjectAssignments.length > 0 && (
                                  <span className="block text-[10px]" style={{ color: 'var(--status-warning)' }}>
                                    Needs assignment: {f.missingSubjectAssignments.join(', ')}
                                  </span>
                                )}
                              </span>
                            ) : f.candidateOptions.length > 0 ? (
                              <span style={{ color: 'var(--status-warning)' }}>
                                Candidates: {f.candidateOptions.map((c) => c.facultyId).join(', ')}
                              </span>
                            ) : (
                              <span style={{ color: 'var(--text-secondary)' }}>Not registered yet</span>
                            )}
                          </td>
                          <td className="p-2.5 font-semibold" style={{ color: f.status === 'REGISTERED' ? 'var(--status-success)' : f.status === 'AMBIGUOUS' ? 'var(--status-warning)' : 'var(--status-error)' }}>
                            {f.status} ({f.matchType})
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              {autoAssignResult && (
                <div className="rounded-xl p-3 text-xs" style={{ backgroundColor: 'var(--status-success-soft)', color: 'var(--status-success)' }}>
                  {revalidatedMessage}
                </div>
              )}
            </>
          )}
        </div>
      )}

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
          aria-label={`Upload ${mode} CSV or Excel file`}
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
          Max 5 MB. Preview creates no accounts or assignments until confirmed.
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

      {facultyResult && (
        <div role="status" className="rounded-xl p-4 text-sm space-y-2" style={{ backgroundColor: 'var(--status-success-soft)', color: 'var(--status-success)' }}>
          <div className="flex items-center gap-2 font-semibold">
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>
              Faculty Import Complete: {facultyResult.successfulRegistrations} registered (PENDING_ACTIVATION),{' '}
              {facultyResult.duplicateRecords} duplicates, {facultyResult.invalidRecords} invalid, {facultyResult.failedRecords} failed
              {' '}out of {facultyResult.totalRecords} total records.
            </span>
          </div>
          {revalidatedMessage && <p className="text-xs">{revalidatedMessage}</p>}
          {facultyResult.activations.length > 0 && (
            <div className="text-xs pt-1" style={{ color: 'var(--text-primary)' }}>
              Issued one-time activation tokens ({facultyResult.activations.length}):{' '}
              {facultyResult.activations.slice(0, 5).map((a) => `${a.facultyId}: ${a.devActivationToken}`).join(' | ')}
              {facultyResult.activations.length > 5 ? ` (+${facultyResult.activations.length - 5} more)` : ''}
            </div>
          )}
        </div>
      )}

      {assignmentResult && (
        <div role="status" className="rounded-xl p-4 text-sm space-y-1" style={{ backgroundColor: 'var(--status-success-soft)', color: 'var(--status-success)' }}>
          <div className="flex items-center gap-2 font-semibold">
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>
              Assignment Import Complete: {assignmentResult.successfulRegistrations} created,{' '}
              {assignmentResult.duplicateRecords} duplicates, {assignmentResult.invalidRecords} invalid, {assignmentResult.failedRecords} failed
              {' '}out of {assignmentResult.totalRecords} total records.
            </span>
          </div>
          {revalidatedMessage && <p className="text-xs">{revalidatedMessage}</p>}
        </div>
      )}

      {/* Student Preview (preserved) */}
      {mode === 'students' && preview && (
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

      {/* Faculty Accounts Preview */}
      {mode === 'faculty' && facultyPreview && (
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Total Records</p>
              <p className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>{facultyPreview.totalRecords}</p>
            </div>
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Valid Records</p>
              <p className="text-2xl font-bold" style={{ color: 'var(--status-success)' }}>{facultyPreview.validRecords}</p>
            </div>
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Duplicate Records</p>
              <p className="text-2xl font-bold" style={{ color: facultyPreview.duplicateRecords > 0 ? 'var(--status-warning)' : 'var(--text-primary)' }}>
                {facultyPreview.duplicateRecords}
              </p>
            </div>
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Invalid Records</p>
              <p className="text-2xl font-bold" style={{ color: facultyPreview.invalidRecords > 0 ? 'var(--status-error)' : 'var(--text-primary)' }}>
                {facultyPreview.invalidRecords}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <input
              type="search"
              value={errorSearch}
              onChange={(e) => setErrorSearch(e.target.value)}
              placeholder="Filter preview by Faculty ID, email, or error..."
              className="rounded-xl px-3.5 py-2 text-sm border w-full sm:w-80"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
            <div className="flex items-center gap-2">
              {(facultyPreview.invalidRecords + facultyPreview.duplicateRecords) > 0 && (
                <a
                  href={`${getApiBaseUrl()}/admin/teachers/import/${facultyPreview.batchId}/errors.csv`}
                  className="rounded-xl px-4 py-2 text-xs font-semibold border"
                  style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}
                >
                  Download Errors CSV
                </a>
              )}
              <button
                type="button"
                disabled={facultyPreview.validRecords === 0 || confirming || Boolean(facultyResult)}
                onClick={() => void handleConfirm()}
                className="rounded-xl px-5 py-2 text-sm font-semibold text-white disabled:opacity-50"
                style={{ background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))' }}
              >
                {confirming ? 'Committing...' : `Confirm & Register (${facultyPreview.validRecords})`}
              </button>
            </div>
          </div>

          <div className="bento-card overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                <tr>
                  <th className="p-3">Row</th>
                  <th className="p-3">Faculty ID</th>
                  <th className="p-3">Name</th>
                  <th className="p-3">Email &amp; Mobile</th>
                  <th className="p-3">Dept / Designation</th>
                  <th className="p-3">Status</th>
                </tr>
              </thead>
              <tbody>
                {filteredFacultyRows.map((r) => (
                  <tr key={r.rowNumber} className="border-b last:border-b-0" style={{ borderColor: 'var(--border-subtle)' }}>
                    <td className="p-3">{r.rowNumber}</td>
                    <td className="p-3 font-mono">{r.facultyId}</td>
                    <td className="p-3">{r.firstName} {r.lastName}</td>
                    <td className="p-3">{r.email}<div className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>{r.mobileNumber}</div></td>
                    <td className="p-3">{r.departmentCode} · {r.designation}</td>
                    <td className="p-3">
                      {r.valid ? (
                        <span style={{ color: 'var(--status-success)' }}>Valid (PENDING_ACTIVATION)</span>
                      ) : (
                        <span style={{ color: r.status === 'DUPLICATE' ? 'var(--status-warning)' : 'var(--status-error)' }}>
                          {r.status}: {r.errorMessage}
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Faculty-Subject Assignments Preview */}
      {mode === 'assignments' && assignmentPreview && (
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Total Records</p>
              <p className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>{assignmentPreview.totalRecords}</p>
            </div>
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Valid Records</p>
              <p className="text-2xl font-bold" style={{ color: 'var(--status-success)' }}>{assignmentPreview.validRecords}</p>
            </div>
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Duplicate Records</p>
              <p className="text-2xl font-bold" style={{ color: assignmentPreview.duplicateRecords > 0 ? 'var(--status-warning)' : 'var(--text-primary)' }}>
                {assignmentPreview.duplicateRecords}
              </p>
            </div>
            <div className="bento-card p-5">
              <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>Invalid Records</p>
              <p className="text-2xl font-bold" style={{ color: assignmentPreview.invalidRecords > 0 ? 'var(--status-error)' : 'var(--text-primary)' }}>
                {assignmentPreview.invalidRecords}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <input
              type="search"
              value={errorSearch}
              onChange={(e) => setErrorSearch(e.target.value)}
              placeholder="Filter preview by Faculty ID, Subject, or error..."
              className="rounded-xl px-3.5 py-2 text-sm border w-full sm:w-80"
              style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            />
            <div className="flex items-center gap-2">
              {(assignmentPreview.invalidRecords + assignmentPreview.duplicateRecords) > 0 && (
                <a
                  href={`${getApiBaseUrl()}/admin/faculty-assignments/import/${assignmentPreview.batchId}/errors.csv`}
                  className="rounded-xl px-4 py-2 text-xs font-semibold border"
                  style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}
                >
                  Download Errors CSV
                </a>
              )}
              <button
                type="button"
                disabled={assignmentPreview.validRecords === 0 || confirming || Boolean(assignmentResult)}
                onClick={() => void handleConfirm()}
                className="rounded-xl px-5 py-2 text-sm font-semibold text-white disabled:opacity-50"
                style={{ background: 'linear-gradient(135deg, var(--brand-primary), var(--brand-secondary))' }}
              >
                {confirming ? 'Committing...' : `Confirm & Assign (${assignmentPreview.validRecords})`}
              </button>
            </div>
          </div>

          <div className="bento-card overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                <tr>
                  <th className="p-3">Row</th>
                  <th className="p-3">Faculty ID</th>
                  <th className="p-3">Subject</th>
                  <th className="p-3">Year / Dept / Sem / Sec</th>
                  <th className="p-3">Status</th>
                </tr>
              </thead>
              <tbody>
                {filteredAssignmentRows.map((r) => (
                  <tr key={r.rowNumber} className="border-b last:border-b-0" style={{ borderColor: 'var(--border-subtle)' }}>
                    <td className="p-3">{r.rowNumber}</td>
                    <td className="p-3 font-mono">{r.facultyId}</td>
                    <td className="p-3 font-mono">{r.subjectCode}</td>
                    <td className="p-3">{r.academicYear} · {r.departmentCode} · Sem {r.semesterNumber ?? '?'} · {r.sectionName}</td>
                    <td className="p-3">
                      {r.valid ? (
                        <span style={{ color: 'var(--status-success)' }}>Valid</span>
                      ) : (
                        <span style={{ color: r.status === 'DUPLICATE' ? 'var(--status-warning)' : 'var(--status-error)' }}>
                          {r.status}: {r.errorMessage}
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
