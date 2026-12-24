import { useCallback, useEffect, useState, type DragEvent, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  CheckCircle2,
  Download,
  FileImage,
  FileText,
  FileUp,
  Plus,
  RefreshCw,
  Trash2,
  XCircle,
} from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { ConflictAlert } from '../../components/timetable/TimetableGrid';
import { useAuth } from '../../context/authContextValue';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import {
  TEACHING_DAYS,
  type ClassType,
  type ClassroomDto,
  type DayOfWeek,
  type ImportEntryDto,
  type ImportJobDetailDto,
  type PeriodDto,
  type TimetableSummaryDto,
  type TimetableUploadPreviewDto,
} from '../../types/timetable';

interface AcademicYearOpt { id: string; yearLabel: string; startDate: string; endDate: string; }
interface DeptOpt { id: string; code: string; name: string; }
interface SemOpt { id: string; semesterNumber: number; }
interface SecOpt { id: string; departmentCode: string; semesterNumber: number; sectionName: string; }
interface SubjectOpt { id: string; code: string; name: string; }
interface AssignmentOpt {
  id: string;
  subjectId: string;
  subjectCode: string;
  subjectName: string;
  facultyId: string;
  teacherName: string;
}

export function AdminTimetableUploadPage() {
  const { user } = useAuth();
  const navigate = useNavigate();

  const [mode, setMode] = useState<'intelligent' | 'spreadsheet'>('intelligent');

  const [years, setYears] = useState<AcademicYearOpt[]>([]);
  const [depts, setDepts] = useState<DeptOpt[]>([]);
  const [sems, setSems] = useState<SemOpt[]>([]);
  const [secs, setSecs] = useState<SecOpt[]>([]);
  const [periods, setPeriods] = useState<PeriodDto[]>([]);
  const [classrooms, setClassrooms] = useState<ClassroomDto[]>([]);
  const [subjects, setSubjects] = useState<SubjectOpt[]>([]);
  const [assignments, setAssignments] = useState<AssignmentOpt[]>([]);

  const [yearId, setYearId] = useState('');
  const [deptId, setDeptId] = useState('');
  const [semId, setSemId] = useState('');
  const [secId, setSecId] = useState('');
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [effectiveTo, setEffectiveTo] = useState('');
  const [selectedPages, setSelectedPages] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [dragOver, setDragOver] = useState(false);

  const [jobDetail, setJobDetail] = useState<ImportJobDetailDto | null>(null);
  const [editingEntry, setEditingEntry] = useState<ImportEntryDto | null>(null);
  const [editDay, setEditDay] = useState<DayOfWeek>('MONDAY');
  const [editPeriodId, setEditPeriodId] = useState('');
  const [editSubjectId, setEditSubjectId] = useState('');
  const [editAssignmentId, setEditAssignmentId] = useState('');
  const [editClassroomId, setEditClassroomId] = useState('');
  const [editClassType, setEditClassType] = useState<ClassType>('LECTURE');
  const [editSpan, setEditSpan] = useState(1);
  const [editBreak, setEditBreak] = useState(false);
  const [saveSubjectAlias, setSaveSubjectAlias] = useState(false);
  const [saveFacultyAlias, setSaveFacultyAlias] = useState(false);

  const [preview, setPreview] = useState<TimetableUploadPreviewDto | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const loadOptions = useCallback(async () => {
    try {
      const [y, d, sm, sc, pr, cl, sb, fa] = await Promise.all([
        apiRequest<AcademicYearOpt[]>('/admin/academic-years'),
        apiRequest<PageResponse<DeptOpt>>('/admin/departments?page=0&size=50'),
        apiRequest<SemOpt[]>('/admin/semesters'),
        apiRequest<SecOpt[]>('/admin/sections'),
        apiRequest<PeriodDto[]>('/admin/periods'),
        apiRequest<PageResponse<ClassroomDto>>('/admin/classrooms?active=true&page=0&size=100'),
        apiRequest<PageResponse<SubjectOpt>>('/admin/subjects?page=0&size=100'),
        apiRequest<PageResponse<AssignmentOpt>>('/admin/faculty-assignments?page=0&size=200'),
      ]);
      setYears(y);
      setDepts(d.content ?? []);
      setSems(sm);
      setSecs(sc);
      setPeriods(pr.filter((p) => p.active && p.periodType === 'TEACHING'));
      setClassrooms(cl.content ?? []);
      setSubjects(sb.content ?? []);
      setAssignments(fa.content ?? []);

      if (y.length > 0) {
        setYearId(y[0].id);
        setEffectiveFrom(y[0].startDate);
        setEffectiveTo(y[0].endDate);
      }
      if ((d.content ?? []).length > 0) setDeptId(d.content[0].id);
      if (sm.length > 0) setSemId(sm[0].id);
      if (sc.length > 0) setSecId(sc[0].id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load academic options.');
    }
  }, []);

  useEffect(() => {
    void loadOptions();
  }, [loadOptions]);

  // Poll active intelligent import job while UPLOADED or PROCESSING
  useEffect(() => {
    const status = jobDetail?.job.jobStatus;
    if (!jobDetail || (status !== 'UPLOADED' && status !== 'PROCESSING')) {
      return;
    }
    const timer = window.setInterval(() => {
      apiRequest<ImportJobDetailDto>(`/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}`)
        .then((res) => setJobDetail(res))
        .catch(() => {});
    }, 1200);
    return () => window.clearInterval(timer);
  }, [jobDetail]);

  const onDropFile = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    setDragOver(false);
    const dropped = e.dataTransfer.files?.[0];
    if (dropped) {
      setFile(dropped);
      setError(null);
    }
  };

  const startIntelligentExtract = async (e: FormEvent) => {
    e.preventDefault();
    if (!file) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    setJobDetail(null);
    try {
      const formData = new FormData();
      formData.append('file', file);
      if (yearId) formData.append('academicYearId', yearId);
      if (deptId) formData.append('departmentId', deptId);
      if (semId) formData.append('semesterId', semId);
      if (secId) formData.append('sectionId', secId);
      if (effectiveFrom) formData.append('effectiveFrom', effectiveFrom);
      if (effectiveTo) formData.append('effectiveTo', effectiveTo);
      if (selectedPages.trim()) formData.append('selectedPages', selectedPages.trim());

      const res = await apiRequest<ImportJobDetailDto>('/admin/timetables/intelligent-import/jobs', {
        method: 'POST',
        body: formData,
      });
      setJobDetail(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Intelligent extraction failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const openEditor = (entry: ImportEntryDto) => {
    setEditingEntry(entry);
    setEditDay(entry.dayOfWeek ?? 'MONDAY');
    setEditPeriodId(entry.periodId ?? (periods[0]?.id ?? ''));
    setEditSubjectId(entry.subjectId ?? '');
    setEditAssignmentId(entry.facultyAssignmentId ?? '');
    setEditClassroomId(entry.classroomId ?? '');
    setEditClassType(entry.classType ?? 'LECTURE');
    setEditSpan(entry.spanPeriods || 1);
    setEditBreak(entry.breakSlot);
    setSaveSubjectAlias(false);
    setSaveFacultyAlias(false);
  };

  const saveEntryEdit = async (e: FormEvent) => {
    e.preventDefault();
    if (!jobDetail || !editingEntry) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/entries/${editingEntry.id}`,
        {
          method: 'PATCH',
          body: JSON.stringify({
            dayOfWeek: editDay,
            periodId: editPeriodId || null,
            subjectId: editSubjectId || null,
            facultyAssignmentId: editAssignmentId || null,
            classroomId: editClassroomId || null,
            classType: editClassType,
            breakSlot: editBreak,
            spanPeriods: editSpan,
            saveSubjectAlias,
            saveFacultyAlias,
          }),
        },
      );
      setJobDetail(updated);
      setEditingEntry(null);
      setFeedback('Entry updated and re-validated.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update entry.');
    } finally {
      setSubmitting(false);
    }
  };

  const deleteEntryRow = async (entryId: string) => {
    if (!jobDetail) return;
    setSubmitting(true);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/entries/${entryId}`,
        { method: 'DELETE' },
      );
      setJobDetail(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to remove row.');
    } finally {
      setSubmitting(false);
    }
  };

  const addBlankRow = async () => {
    if (!jobDetail) return;
    setSubmitting(true);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/entries`,
        {
          method: 'POST',
          body: JSON.stringify({
            dayOfWeek: 'MONDAY',
            periodId: periods[0]?.id ?? null,
            subjectId: subjects[0]?.id ?? null,
            facultyAssignmentId: assignments[0]?.id ?? null,
            classroomId: classrooms[0]?.id ?? null,
            classType: 'LECTURE',
            breakSlot: false,
            spanPeriods: 1,
            saveSubjectAlias: false,
            saveFacultyAlias: false,
          }),
        },
      );
      setJobDetail(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to add entry.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleJobAction = async (action: 'cancel' | 'retry') => {
    if (!jobDetail) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/${action}`,
        { method: 'POST' },
      );
      setJobDetail(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : `Failed to ${action} job.`);
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveDraft = async () => {
    if (!jobDetail) return;
    setSubmitting(true);
    setError(null);
    try {
      const draft = await apiRequest<TimetableSummaryDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/save-draft`,
        { method: 'POST' },
      );
      navigate(`/admin/timetable/${draft.id}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save draft.');
    } finally {
      setSubmitting(false);
    }
  };

  const handlePublishJob = async () => {
    if (!jobDetail) return;
    setSubmitting(true);
    setError(null);
    try {
      const published = await apiRequest<TimetableSummaryDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/publish`,
        { method: 'POST' },
      );
      navigate(`/admin/timetable/${published.id}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to publish timetable.');
    } finally {
      setSubmitting(false);
    }
  };

  // Legacy spreadsheet handlers preserved
  const onPreview = async (e: FormEvent) => {
    e.preventDefault();
    if (!file) return;
    setSubmitting(true);
    setError(null);
    setPreview(null);
    try {
      const formData = new FormData();
      formData.append('file', file);
      formData.append('academicYearId', yearId);
      formData.append('departmentId', deptId);
      formData.append('semesterId', semId);
      formData.append('sectionId', secId);
      formData.append('effectiveFrom', effectiveFrom);
      formData.append('effectiveTo', effectiveTo);
      const res = await apiRequest<TimetableUploadPreviewDto>('/admin/timetables/import/preview', {
        method: 'POST',
        body: formData,
      });
      setPreview(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Upload preview failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const onConfirm = async () => {
    if (!preview) return;
    setSubmitting(true);
    setError(null);
    try {
      const draft = await apiRequest<TimetableSummaryDto>('/admin/timetables/import/confirm', {
        method: 'POST',
        body: JSON.stringify({ batchId: preview.batchId, publishImmediately: false }),
      });
      navigate(`/admin/timetable/${draft.id}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Confirm import failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const downloadCsvTemplate = () => {
    window.open(`${getApiBaseUrl()}/admin/timetables/import/template`, '_blank', 'noopener');
  };

  const subjectLabel = (id: string | null) => {
    const s = subjects.find((x) => x.id === id);
    return s ? `${s.code} — ${s.name}` : 'Unmapped';
  };
  const assignmentLabel = (id: string | null) => {
    const a = assignments.find((x) => x.id === id);
    return a ? `${a.facultyId} (${a.teacherName})` : 'Unmapped';
  };
  const roomLabel = (id: string | null) => {
    const c = classrooms.find((x) => x.id === id);
    return c ? c.roomCode : 'Unmapped';
  };
  const periodLabel = (id: string | null) => {
    const p = periods.find((x) => x.id === id);
    return p ? `P${p.periodNumber} (${p.startTime.slice(0, 5)}-${p.endTime.slice(0, 5)})` : 'Unmapped';
  };

  const hasUnresolved = Boolean(
    jobDetail?.entries.some(
      (e) =>
        !e.breakSlot &&
        (e.matchStatus === 'UNRECOGNIZED' ||
          e.matchStatus === 'MISSING_REQUIRED' ||
          e.matchStatus === 'CONFLICT'),
    ),
  );

  return (
    <AuthenticatedShell
      roleTitle="Intelligent Timetable Import"
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setMode('intelligent')}
              className="rounded-xl px-4 py-2 text-xs font-semibold border"
              style={{
                backgroundColor: mode === 'intelligent' ? 'var(--brand-primary)' : 'var(--bg-card)',
                color: mode === 'intelligent' ? '#ffffff' : 'var(--text-primary)',
                borderColor: 'var(--border-subtle)',
              }}
            >
              Intelligent PDF / Image / OCR Import
            </button>
            <button
              type="button"
              onClick={() => setMode('spreadsheet')}
              className="rounded-xl px-4 py-2 text-xs font-semibold border"
              style={{
                backgroundColor: mode === 'spreadsheet' ? 'var(--brand-primary)' : 'var(--bg-card)',
                color: mode === 'spreadsheet' ? '#ffffff' : 'var(--text-primary)',
                borderColor: 'var(--border-subtle)',
              }}
            >
              Standard CSV / XLSX Template
            </button>
          </div>
          <button
            type="button"
            onClick={downloadCsvTemplate}
            className="inline-flex items-center gap-2 rounded-xl border px-3 py-2 text-xs font-medium"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            <Download className="h-3.5 w-3.5" /> Download CSV Template
          </button>
        </div>

        {error && (
          <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)' }}>
            {error}
          </div>
        )}
        {feedback && (
          <div className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)' }}>
            {feedback}
          </div>
        )}

        <form
          onSubmit={(e) => void (mode === 'intelligent' ? startIntelligentExtract(e) : onPreview(e))}
          className="bento-card p-5 space-y-4"
        >
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 text-xs">
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Academic Year</span>
              <select
                value={yearId}
                onChange={(e) => setYearId(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                {years.map((y) => <option key={y.id} value={y.id}>{y.yearLabel}</option>)}
              </select>
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Department</span>
              <select
                value={deptId}
                onChange={(e) => setDeptId(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                {depts.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
              </select>
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Semester</span>
              <select
                value={semId}
                onChange={(e) => setSemId(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                {sems.map((s) => <option key={s.id} value={s.id}>Semester {s.semesterNumber}</option>)}
              </select>
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Section</span>
              <select
                value={secId}
                onChange={(e) => setSecId(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                {secs.map((s) => <option key={s.id} value={s.id}>{s.departmentCode} Sem {s.semesterNumber} - {s.sectionName}</option>)}
              </select>
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Effective From</span>
              <input
                type="date"
                value={effectiveFrom}
                onChange={(e) => setEffectiveFrom(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                required
              />
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>Effective To</span>
              <input
                type="date"
                value={effectiveTo}
                onChange={(e) => setEffectiveTo(e.target.value)}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                required
              />
            </label>
          </div>

          <div
            onDragOver={(e) => { e.preventDefault(); setDragOver(true); }}
            onDragLeave={() => setDragOver(false)}
            onDrop={onDropFile}
            className="rounded-2xl border-2 border-dashed p-6 text-center transition-colors"
            style={{
              borderColor: dragOver ? 'var(--brand-primary)' : 'var(--border-subtle)',
              backgroundColor: 'var(--bg-main)',
            }}
          >
            <FileImage className="mx-auto h-7 w-7 mb-2" style={{ color: 'var(--brand-primary)' }} />
            <p className="text-sm font-medium" style={{ color: 'var(--text-primary)' }}>
              Drag & drop a timetable PDF, screenshot, photo, or spreadsheet
            </p>
            <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
              Supported: Digital/Scanned PDF, PNG, JPG/JPEG, WEBP, XLSX, CSV (Max 10 MB)
            </p>
            <input
              type="file"
              aria-label="Timetable Document File"
              accept={mode === 'intelligent' ? '.pdf,.png,.jpg,.jpeg,.webp,.xlsx,.csv' : '.csv,.xlsx'}
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="mt-3 text-xs"
            />
            {file && (
              <p className="mt-2 text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                Selected: {file.name} ({Math.max(1, Math.round(file.size / 1024))} KB)
              </p>
            )}
          </div>

          {mode === 'intelligent' && (
            <div className="flex flex-wrap items-center gap-3">
              <label className="text-xs flex items-center gap-2">
                <span style={{ color: 'var(--text-secondary)' }}>PDF Pages (optional):</span>
                <input
                  type="text"
                  placeholder="e.g. 1 or 1-3"
                  value={selectedPages}
                  onChange={(e) => setSelectedPages(e.target.value)}
                  className="rounded-xl border px-2.5 py-1.5 text-xs w-32"
                  style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                />
              </label>
            </div>
          )}

          <button
            type="submit"
            disabled={!file || submitting}
            className="inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
            style={{ backgroundColor: 'var(--brand-primary)' }}
          >
            <FileUp className="h-4 w-4" />
            {submitting
              ? 'Processing...'
              : mode === 'intelligent'
                ? 'Extract Timetable'
                : 'Validate & Preview Upload'}
          </button>
        </form>

        {mode === 'intelligent' && jobDetail && (
          <div className="space-y-4">
            <div className="bento-card p-5 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                    Import Job: {jobDetail.job.originalFilename} ({jobDetail.job.sourceFormat})
                  </h3>
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                    Status: <strong>{jobDetail.job.jobStatus}</strong> · Method: {jobDetail.job.extractionMethod ?? 'Pending'} · Progress: {jobDetail.job.progressPercent}%
                    {jobDetail.job.extractedInstitutionName ? ` · Institution: ${jobDetail.job.extractedInstitutionName}` : ''}
                  </p>
                </div>
                <div className="flex flex-wrap gap-2">
                  {(jobDetail.job.jobStatus === 'FAILED' || jobDetail.job.jobStatus === 'CANCELLED') && (
                    <button
                      type="button"
                      onClick={() => void handleJobAction('retry')}
                      className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      <RefreshCw className="h-3.5 w-3.5" /> Retry
                    </button>
                  )}
                  {jobDetail.job.jobStatus !== 'PUBLISHED' && jobDetail.job.jobStatus !== 'CANCELLED' && (
                    <button
                      type="button"
                      onClick={() => void handleJobAction('cancel')}
                      className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                    >
                      <XCircle className="h-3.5 w-3.5" /> Cancel Job
                    </button>
                  )}
                </div>
              </div>

              {jobDetail.warnings.length > 0 && (
                <div className="rounded-xl border p-3 text-xs space-y-1" style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-warning)' }}>
                  {jobDetail.warnings.map((w, i) => (
                    <p key={i} className="flex items-center gap-1.5">
                      <AlertTriangle className="h-3.5 w-3.5 shrink-0" /> {w}
                    </p>
                  ))}
                </div>
              )}

              {jobDetail.job.errorMessage && (
                <p className="text-xs" style={{ color: 'var(--status-error)' }}>
                  {jobDetail.job.errorMessage}
                </p>
              )}
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
              {/* Side-by-side Original Document Preview */}
              <div className="bento-card p-4 lg:col-span-4 space-y-2">
                <h4 className="text-xs font-semibold flex items-center gap-1.5" style={{ color: 'var(--text-primary)' }}>
                  <FileText className="h-4 w-4" /> Original Source Document
                </h4>
                {jobDetail.job.sourceFormat === 'PNG' || jobDetail.job.sourceFormat === 'JPEG' || jobDetail.job.sourceFormat === 'WEBP' ? (
                  <img
                    src={`${getApiBaseUrl()}/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/source`}
                    alt="Uploaded timetable document"
                    className="w-full rounded-xl border object-contain max-h-[520px]"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  />
                ) : jobDetail.job.sourceFormat === 'PDF' ? (
                  <iframe
                    title="Original Timetable PDF"
                    src={`${getApiBaseUrl()}/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/source`}
                    className="w-full h-[520px] rounded-xl border"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  />
                ) : (
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                    Spreadsheet source ({jobDetail.job.originalFilename}) parsed into editable rows.
                  </p>
                )}
              </div>

              {/* Editable Extracted Timetable Review Table */}
              <div className="bento-card p-4 lg:col-span-8 space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h4 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                    Extracted Timetable Entries ({jobDetail.entries.length})
                  </h4>
                  <button
                    type="button"
                    onClick={() => void addBlankRow()}
                    className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                  >
                    <Plus className="h-3.5 w-3.5" /> Add Slot
                  </button>
                </div>

                {editingEntry && (
                  <form onSubmit={(e) => void saveEntryEdit(e)} className="rounded-xl border p-4 space-y-3" style={{ borderColor: 'var(--brand-primary)' }}>
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                        Edit Entry #{editingEntry.rowIndex + 1} ({editingEntry.rawSubjectText ?? 'Manual'})
                      </span>
                      <button type="button" onClick={() => setEditingEntry(null)} className="text-xs underline">
                        Close
                      </button>
                    </div>
                    <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 text-xs">
                      <select value={editDay} onChange={(e) => setEditDay(e.target.value as DayOfWeek)} className="rounded-xl border px-2.5 py-1.5" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                        {TEACHING_DAYS.map((d) => <option key={d} value={d}>{d}</option>)}
                      </select>
                      <select value={editPeriodId} onChange={(e) => setEditPeriodId(e.target.value)} className="rounded-xl border px-2.5 py-1.5" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                        <option value="">Select Period</option>
                        {periods.map((p) => <option key={p.id} value={p.id}>P{p.periodNumber} ({p.startTime.slice(0, 5)}-{p.endTime.slice(0, 5)})</option>)}
                      </select>
                      <select value={editSubjectId} onChange={(e) => setEditSubjectId(e.target.value)} className="rounded-xl border px-2.5 py-1.5" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                        <option value="">Select Subject</option>
                        {subjects.map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}
                      </select>
                      <select value={editAssignmentId} onChange={(e) => setEditAssignmentId(e.target.value)} className="rounded-xl border px-2.5 py-1.5" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                        <option value="">Select Faculty Assignment</option>
                        {assignments.map((a) => <option key={a.id} value={a.id}>{a.subjectCode} · {a.facultyId} ({a.teacherName})</option>)}
                      </select>
                      <select value={editClassroomId} onChange={(e) => setEditClassroomId(e.target.value)} className="rounded-xl border px-2.5 py-1.5" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                        <option value="">Select Classroom</option>
                        {classrooms.map((c) => <option key={c.id} value={c.id}>{c.roomCode} — {c.roomName}</option>)}
                      </select>
                      <select value={editClassType} onChange={(e) => setEditClassType(e.target.value as ClassType)} className="rounded-xl border px-2.5 py-1.5" style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                        <option value="LECTURE">LECTURE</option>
                        <option value="LAB">LAB</option>
                        <option value="TUTORIAL">TUTORIAL</option>
                      </select>
                    </div>
                    <div className="flex flex-wrap items-center gap-4 text-xs">
                      <label className="flex items-center gap-1.5">
                        <span>Periods Span:</span>
                        <input type="number" min={1} max={4} value={editSpan} onChange={(e) => setEditSpan(Number(e.target.value))} className="w-16 rounded-lg border px-2 py-1" />
                      </label>
                      <label className="flex items-center gap-1.5">
                        <input type="checkbox" checked={editBreak} onChange={(e) => setEditBreak(e.target.checked)} />
                        <span>Break Slot</span>
                      </label>
                      <label className="flex items-center gap-1.5">
                        <input type="checkbox" checked={saveSubjectAlias} onChange={(e) => setSaveSubjectAlias(e.target.checked)} />
                        <span>Save Subject Alias</span>
                      </label>
                      <label className="flex items-center gap-1.5">
                        <input type="checkbox" checked={saveFacultyAlias} onChange={(e) => setSaveFacultyAlias(e.target.checked)} />
                        <span>Save Faculty Alias</span>
                      </label>
                      <button type="submit" className="rounded-xl px-3 py-1.5 text-xs font-semibold text-white" style={{ backgroundColor: 'var(--brand-primary)' }}>
                        Apply Changes
                      </button>
                    </div>
                  </form>
                )}

                <div className="overflow-x-auto">
                  <table className="w-full text-xs text-left">
                    <thead>
                      <tr className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                        <th className="py-2 pr-2">Day / Period</th>
                        <th className="py-2 pr-2">Subject</th>
                        <th className="py-2 pr-2">Faculty</th>
                        <th className="py-2 pr-2">Room</th>
                        <th className="py-2 pr-2">Status</th>
                        <th className="py-2 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {jobDetail.entries.map((entry) => (
                        <tr key={entry.id} className="border-b" style={{ borderColor: 'var(--border-subtle)' }}>
                          <td className="py-2 pr-2">
                            <div className="font-semibold">{entry.dayOfWeek ?? entry.rawDayText ?? '—'}</div>
                            <div style={{ color: 'var(--text-secondary)' }}>{periodLabel(entry.periodId)}</div>
                          </td>
                          <td className="py-2 pr-2">
                            <div>{subjectLabel(entry.subjectId)}</div>
                            {entry.rawSubjectText && <div className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>Raw: {entry.rawSubjectText}</div>}
                          </td>
                          <td className="py-2 pr-2">
                            <div>{assignmentLabel(entry.facultyAssignmentId)}</div>
                            {entry.rawFacultyText && <div className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>Raw: {entry.rawFacultyText}</div>}
                          </td>
                          <td className="py-2 pr-2">{roomLabel(entry.classroomId)}</td>
                          <td className="py-2 pr-2">
                            <span
                              className="inline-block rounded-full border px-2 py-0.5 text-[10px] font-semibold"
                              style={{
                                borderColor: 'var(--border-subtle)',
                                color:
                                  entry.matchStatus === 'EXACT_MATCH'
                                    ? 'var(--status-success)'
                                    : entry.matchStatus === 'SUGGESTED_MATCH'
                                      ? 'var(--status-warning)'
                                      : entry.matchStatus === 'BREAK_IGNORED'
                                        ? 'var(--text-secondary)'
                                        : 'var(--status-error)',
                              }}
                            >
                              {entry.matchStatus}
                            </span>
                            {entry.confidenceNote && (
                              <div className="text-[10px] mt-0.5" style={{ color: 'var(--text-secondary)' }}>
                                {entry.confidenceNote}
                              </div>
                            )}
                          </td>
                          <td className="py-2 text-right space-x-2">
                            <button type="button" onClick={() => openEditor(entry)} className="underline text-xs" style={{ color: 'var(--brand-primary)' }}>
                              Edit
                            </button>
                            <button type="button" onClick={() => void deleteEntryRow(entry.id)} aria-label="Remove entry" className="inline-flex items-center" style={{ color: 'var(--status-error)' }}>
                              <Trash2 className="h-3.5 w-3.5" />
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div className="flex flex-wrap items-center justify-end gap-3 pt-2">
                  <button
                    type="button"
                    disabled={submitting || jobDetail.entries.length === 0}
                    onClick={() => void handleSaveDraft()}
                    className="rounded-xl border px-4 py-2 text-xs font-semibold disabled:opacity-50"
                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  >
                    Save as Draft
                  </button>
                  <button
                    type="button"
                    disabled={submitting || hasUnresolved || jobDetail.entries.filter((e) => !e.breakSlot).length === 0}
                    onClick={() => void handlePublishJob()}
                    className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white disabled:opacity-50"
                    style={{ backgroundColor: 'var(--status-success)' }}
                  >
                    <CheckCircle2 className="h-4 w-4" /> Confirm & Publish
                  </button>
                </div>
              </div>
            </div>
          </div>
        )}

        {mode === 'spreadsheet' && preview && (
          <div className="bento-card p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Upload Validation Preview: {preview.filename}
                </h3>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  Total: {preview.totalRows} · Valid: {preview.validRows} · Invalid: {preview.invalidRows}
                </p>
              </div>
              {preview.readyToConfirm && (
                <button
                  type="button"
                  disabled={submitting}
                  onClick={() => void onConfirm()}
                  className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white"
                  style={{ backgroundColor: 'var(--status-success)' }}
                >
                  <CheckCircle2 className="h-4 w-4" /> Confirm & Create Draft
                </button>
              )}
            </div>
            <ConflictAlert conflicts={preview.conflicts} />
          </div>
        )}
      </div>
    </AuthenticatedShell>
  );
}
