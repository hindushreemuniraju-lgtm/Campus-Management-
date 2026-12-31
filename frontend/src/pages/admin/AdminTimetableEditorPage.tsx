import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  AlertCircle,
  Archive,
  ArrowLeft,
  CheckCircle2,
  Download,
  History,
  Pencil,
  Plus,
  Printer,
  Replace,
  Save,
  ShieldAlert,
  Trash2,
} from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { ConfirmActionDialog } from '../../components/timetable/ConfirmActionDialog';
import { ConflictAlert, TimetableVersionBadge, WeeklyTimetableGrid } from '../../components/timetable/TimetableGrid';
import { useAuth } from '../../context/authContextValue';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import {
  ACTIVITY_CLASS_TYPES,
  CLASS_TYPE_OPTIONS,
  TEACHING_DAYS,
  type ClassType,
  type ClassroomDto,
  type DayOfWeek,
  type PeriodDto,
  type ScheduleSlotDto,
  type TimetableConflictDto,
  type TimetableDetailDto,
  type TimetableEntryDto,
  type TimetableSummaryDto,
  type TimetableValidationResultDto,
} from '../../types/timetable';

interface AcademicYearOpt { id: string; yearLabel: string; startDate: string; endDate: string; }
interface DeptOpt { id: string; code: string; name: string; }
interface SemOpt { id: string; academicYearId: string; semesterNumber: number; }
interface SecOpt { id: string; departmentId: string; semesterId: string; departmentCode: string; semesterNumber: number; sectionName: string; }
interface AssignmentOpt {
  id: string;
  facultyId: string;
  teacherName: string;
  subjectId: string;
  subjectCode: string;
  subjectName: string;
  departmentCode: string;
  academicYearLabel: string;
  semesterNumber: number;
  sectionId: string;
  active: boolean;
}

type PendingEditorAction =
  | { type: 'delete-entry'; entry: TimetableEntryDto }
  | { type: 'delete-draft' }
  | { type: 'archive' }
  | { type: 'replace' }
  | { type: 'publish-replace'; overlapMessage: string };

export function AdminTimetableEditorPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { user } = useAuth();

  const [detail, setDetail] = useState<TimetableDetailDto | null>(null);
  const [versions, setVersions] = useState<TimetableSummaryDto[]>([]);
  const [conflicts, setConflicts] = useState<TimetableConflictDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [pendingAction, setPendingAction] = useState<PendingEditorAction | null>(null);

  // Create draft form
  const [years, setYears] = useState<AcademicYearOpt[]>([]);
  const [depts, setDepts] = useState<DeptOpt[]>([]);
  const [sems, setSems] = useState<SemOpt[]>([]);
  const [secs, setSecs] = useState<SecOpt[]>([]);
  const [yearId, setYearId] = useState('');
  const [deptId, setDeptId] = useState('');
  const [semId, setSemId] = useState('');
  const [secId, setSecId] = useState('');
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [effectiveTo, setEffectiveTo] = useState('');

  // Draft metadata edit form
  const [draftFrom, setDraftFrom] = useState('');
  const [draftTo, setDraftTo] = useState('');

  // Add/Edit entry form
  const [periods, setPeriods] = useState<PeriodDto[]>([]);
  const [rooms, setRooms] = useState<ClassroomDto[]>([]);
  const [assignments, setAssignments] = useState<AssignmentOpt[]>([]);
  const [editingEntryId, setEditingEntryId] = useState<string | null>(null);
  const [dayOfWeek, setDayOfWeek] = useState<DayOfWeek>('MONDAY');
  const [periodId, setPeriodId] = useState('');
  const [assignmentId, setAssignmentId] = useState('');
  const [classroomId, setClassroomId] = useState('');
  const [classType, setClassType] = useState<ClassType>('LECTURE');
  const [confirmNoFaculty, setConfirmNoFaculty] = useState(false);

  const loadCreateOptions = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [y, d, sm, sc] = await Promise.all([
        apiRequest<AcademicYearOpt[]>('/admin/academic-years'),
        apiRequest<PageResponse<DeptOpt>>('/admin/departments?page=0&size=50'),
        apiRequest<SemOpt[]>('/admin/semesters'),
        apiRequest<SecOpt[]>('/admin/sections'),
      ]);
      setYears(y);
      setDepts(d.content);
      setSems(sm);
      setSecs(sc);
      if (y.length > 0) {
        setYearId((prev) => prev || y[0].id);
        setEffectiveFrom((prev) => prev || y[0].startDate);
        setEffectiveTo((prev) => prev || y[0].endDate);
      }
      if (d.content.length > 0) setDeptId((prev) => prev || d.content[0].id);
      if (sm.length > 0) setSemId((prev) => prev || sm[0].id);
      if (sc.length > 0) setSecId((prev) => prev || sc[0].id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load academic options.');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadDetail = useCallback(async (versionId: string) => {
    setLoading(true);
    setError(null);
    try {
      const [dt, versionHistory] = await Promise.all([
        apiRequest<TimetableDetailDto>(`/admin/timetables/${versionId}`),
        apiRequest<TimetableSummaryDto[]>(`/admin/timetables/${versionId}/versions`).catch(() => [] as TimetableSummaryDto[]),
      ]);
      const [roomPage, assignPage] = await Promise.all([
        apiRequest<PageResponse<ClassroomDto>>('/admin/classrooms?active=true&page=0&size=100'),
        apiRequest<PageResponse<AssignmentOpt>>(
          `/admin/faculty-assignments?sectionId=${dt.summary.sectionId}&activeOnly=true&page=0&size=100`,
        ),
      ]);

      setDetail(dt);
      setVersions(Array.isArray(versionHistory) ? versionHistory : []);
      setDraftFrom(dt.summary.effectiveFrom);
      setDraftTo(dt.summary.effectiveTo);

      const teachingPeriods = dt.periods.filter((p) => p.periodType === 'TEACHING' && p.active);
      const activeRooms = roomPage.content.filter((r) => r.active);
      const eligibleAssignments = assignPage.content.filter(
        (a) =>
          a.active &&
          a.sectionId === dt.summary.sectionId &&
          a.departmentCode === dt.summary.departmentCode &&
          a.academicYearLabel === dt.summary.academicYearLabel &&
          a.semesterNumber === dt.summary.semesterNumber,
      );

      setPeriods(teachingPeriods);
      setRooms(activeRooms);
      setAssignments(eligibleAssignments);

      setPeriodId((prev) =>
        teachingPeriods.some((p) => p.id === prev) ? prev : (teachingPeriods[0]?.id ?? ''),
      );
      setClassroomId((prev) =>
        activeRooms.some((r) => r.id === prev) ? prev : (activeRooms[0]?.id ?? ''),
      );
      setAssignmentId((prev) =>
        eligibleAssignments.some((a) => a.id === prev) ? prev : (eligibleAssignments[0]?.id ?? ''),
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load timetable detail.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    setEditingEntryId(null);
    setConflicts([]);
    if (!id) {
      void loadCreateOptions();
    } else {
      void loadDetail(id);
    }
  }, [id, loadCreateOptions, loadDetail]);

  const onCreateDraft = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setFeedback(null);
    setSubmitting(true);
    try {
      const created = await apiRequest<TimetableSummaryDto>('/admin/timetables', {
        method: 'POST',
        body: JSON.stringify({
          academicYearId: yearId,
          departmentId: deptId,
          semesterId: semId,
          sectionId: secId,
          effectiveFrom,
          effectiveTo,
        }),
      });
      navigate(`/admin/timetable/${created.id}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create timetable draft.');
    } finally {
      setSubmitting(false);
    }
  };

  const onSaveDraftDates = async (e: FormEvent) => {
    e.preventDefault();
    if (!id) return;
    setError(null);
    setFeedback(null);
    setSubmitting(true);
    try {
      await apiRequest<TimetableSummaryDto>(`/admin/timetables/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ effectiveFrom: draftFrom, effectiveTo: draftTo }),
      });
      setFeedback('Draft effective dates updated.');
      await loadDetail(id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update draft dates.');
    } finally {
      setSubmitting(false);
    }
  };

  const startEditingEntry = (entry: TimetableEntryDto) => {
    setEditingEntryId(entry.id);
    setDayOfWeek(entry.dayOfWeek);
    setPeriodId(entry.periodId);
    setAssignmentId(entry.facultyAssignmentId ?? '');
    setClassroomId(entry.classroomId);
    setClassType(entry.classType);
    setConfirmNoFaculty(Boolean(entry.facultyExemptConfirmed));
    setError(null);
    setFeedback(`Editing ${entry.dayOfWeek} · ${entry.periodLabel} (${entry.subjectCode}). Save changes below or cancel.`);
  };

  const cancelEditingEntry = () => {
    setEditingEntryId(null);
    setFeedback(null);
  };

  const onSaveEntry = async (e: FormEvent) => {
    e.preventDefault();
    if (!id) return;
    setError(null);
    setFeedback(null);
    setConflicts([]);
    const isActivityType = ACTIVITY_CLASS_TYPES.includes(classType);
    const chosenAssign = assignments.find((a) => a.id === assignmentId);
    const fallbackSubjectId = chosenAssign?.subjectId ?? detail?.entries.find((en) => en.id === editingEntryId)?.subjectId;
    if (!chosenAssign && !(isActivityType && confirmNoFaculty && fallbackSubjectId)) {
      setError(
        isActivityType
          ? 'Select an eligible faculty assignment, or confirm institutional policy exemption to save without faculty.'
          : 'Select an eligible faculty assignment before saving a class.',
      );
      return;
    }

    setSubmitting(true);
    try {
      const payload = JSON.stringify({
        dayOfWeek,
        periodId,
        subjectId: chosenAssign ? chosenAssign.subjectId : fallbackSubjectId,
        facultyAssignmentId: chosenAssign ? chosenAssign.id : null,
        classroomId,
        classType,
        confirmNoFaculty: !chosenAssign && isActivityType ? confirmNoFaculty : false,
      });
      if (editingEntryId) {
        await apiRequest(`/admin/timetables/${id}/entries/${editingEntryId}`, {
          method: 'PATCH',
          body: payload,
        });
        setEditingEntryId(null);
        setFeedback('Scheduled class updated.');
      } else {
        await apiRequest(`/admin/timetables/${id}/entries`, {
          method: 'POST',
          body: payload,
        });
        setFeedback('Class added to draft.');
      }
      await loadDetail(id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save class.');
    } finally {
      setSubmitting(false);
    }
  };

  const onValidate = async () => {
    if (!id) return;
    setError(null);
    setFeedback(null);
    try {
      const res = await apiRequest<TimetableValidationResultDto>(`/admin/timetables/${id}/validate`, { method: 'POST' });
      setConflicts(res.conflicts);
      if (res.valid) {
        setError(null);
        setFeedback('Validation passed with zero scheduling conflicts.');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Validation failed.');
    }
  };

  const onPublish = async () => {
    if (!id || !detail || detail.entries.length === 0) return;
    setError(null);
    setFeedback(null);
    setConflicts([]);
    setSubmitting(true);
    try {
      const updated = await apiRequest<TimetableSummaryDto>(`/admin/timetables/${id}/publish`, { method: 'POST' });
      setError(null);
      setFeedback(`Published version v${updated.versionNumber}! Now visible to assigned lecturers and students.`);
      await loadDetail(id);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Publish failed.';
      if (msg.toLowerCase().includes('already covers these effective dates') || msg.toLowerCase().includes('replace published')) {
        setPendingAction({ type: 'publish-replace', overlapMessage: msg });
      } else {
        setError(msg);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const executePendingAction = async ({ note, checked }: { note: string; checked: boolean }) => {
    if (!pendingAction || !id) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      if (pendingAction.type === 'delete-entry') {
        await apiRequest(`/admin/timetables/${id}/entries/${pendingAction.entry.id}`, { method: 'DELETE' });
        if (editingEntryId === pendingAction.entry.id) setEditingEntryId(null);
        setFeedback('Class removed from draft.');
        setPendingAction(null);
        await loadDetail(id);
      } else if (pendingAction.type === 'delete-draft') {
        await apiRequest(`/admin/timetables/${id}`, { method: 'DELETE' });
        setPendingAction(null);
        navigate('/admin/timetable');
      } else if (pendingAction.type === 'archive') {
        await apiRequest(`/admin/timetables/${id}/archive`, {
          method: 'POST',
          body: JSON.stringify({ reason: note || undefined }),
        });
        setFeedback('Published timetable archived. History, attendance, and audit logs remain preserved.');
        setPendingAction(null);
        await loadDetail(id);
      } else if (pendingAction.type === 'replace') {
        const created = await apiRequest<TimetableSummaryDto>(`/admin/timetables/${id}/create-replacement-draft`, {
          method: 'POST',
          body: JSON.stringify({ copyEntries: checked }),
        });
        setPendingAction(null);
        navigate(`/admin/timetable/${created.id}`);
      } else if (pendingAction.type === 'publish-replace') {
        const updated = await apiRequest<TimetableSummaryDto>(`/admin/timetables/${id}/publish`, {
          method: 'POST',
          body: JSON.stringify({
            replaceOverlappingPublished: true,
            archiveReason: note || undefined,
          }),
        });
        setFeedback(`Published v${updated.versionNumber} and archived the previous overlapping version atomically.`);
        setPendingAction(null);
        await loadDetail(id);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Action failed.');
      setPendingAction(null);
    } finally {
      setSubmitting(false);
    }
  };

  const inputStyle = {
    backgroundColor: 'var(--bg-main)',
    borderColor: 'var(--border-subtle)',
    color: 'var(--text-primary)',
  };

  const gridSlots: ScheduleSlotDto[] = detail
    ? detail.entries.map((e) => ({
        timetableEntryId: e.id,
        timetableVersionId: detail.summary.id,
        facultyAssignmentId: e.facultyAssignmentId,
        dayOfWeek: e.dayOfWeek,
        periodNumber: e.periodNumber,
        periodLabel: e.periodLabel,
        periodType: 'TEACHING',
        startTime: e.startTime,
        endTime: e.endTime,
        subjectCode: e.subjectCode,
        subjectName: e.subjectName,
        classType: e.classType,
        classroomCode: e.roomCode,
        classroomName: e.roomName,
        building: '',
        lecturerName: e.teacherName,
        facultyId: e.facultyId,
        departmentCode: detail.summary.departmentCode,
        semesterNumber: detail.summary.semesterNumber,
        sectionName: detail.summary.sectionName,
        currentClass: false,
        upcomingClass: false,
        coFacultyLabels: e.coFacultyLabels,
        blockStartTime: e.blockStartTime,
        blockEndTime: e.blockEndTime,
      }))
    : [];

  const missingPeriods = periods.length === 0;
  const missingAssignments = assignments.length === 0;
  const missingRooms = rooms.length === 0;
  const hasMissingPrerequisites = missingPeriods || missingAssignments || missingRooms;
  const addDisabled = submitting || !assignmentId || !periodId || !classroomId;
  const publishDisabled = submitting || !detail || detail.entries.length === 0;
  const canDeleteDraft = detail?.summary.status === 'DRAFT' && detail.summary.deletable !== false;

  let addDisabledReason = '';
  if (hasMissingPrerequisites) {
    const missingList: string[] = [];
    if (missingPeriods) missingList.push('active teaching periods');
    if (missingAssignments) missingList.push('eligible faculty assignments');
    if (missingRooms) missingList.push('active classrooms');
    addDisabledReason = `Add Class is disabled until you configure: ${missingList.join(', ')}.`;
  } else if (!periodId || !assignmentId || !classroomId) {
    addDisabledReason = 'Select a period, subject & lecturer assignment, and classroom to enable Add Class.';
  }

  return (
    <AuthenticatedShell
      roleTitle={id ? 'Timetable Editor' : 'Create Timetable Draft'}
      userTitle={user?.loginIdentifier ?? 'Administrator'}
      navItems={ADMIN_NAV_ITEMS}
    >
      <div className="space-y-6">
        <div className="print:hidden">
          <Link
            to="/admin/timetable"
            className="inline-flex items-center gap-1.5 text-xs font-semibold min-h-[36px]"
            style={{ color: 'var(--brand-primary)' }}
          >
            <ArrowLeft className="h-3.5 w-3.5" /> Back to Timetable Versions
          </Link>
        </div>

        {loading && <div className="bento-card h-36 animate-pulse" aria-label="Loading timetable editor" />}
        {error && <div role="alert" className="bento-card p-4 text-sm" style={{ color: 'var(--status-error)', borderColor: 'var(--status-error)' }}>{error}</div>}
        {feedback && <div role="status" className="bento-card p-4 text-sm" style={{ color: 'var(--status-success)', borderColor: 'var(--status-success)' }}>{feedback}</div>}
        <ConflictAlert conflicts={conflicts} />

        {!id && !loading && (
          <form onSubmit={(e) => void onCreateDraft(e)} className="bento-card p-5 sm:p-6 space-y-4 max-w-2xl">
            <h2 className="text-lg font-semibold" style={{ color: 'var(--text-primary)' }}>
              New Timetable Draft
            </h2>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1">
                <label htmlFor="draft-year" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  Academic Year
                </label>
                <select
                  id="draft-year"
                  required
                  value={yearId}
                  onChange={(e) => {
                    const nextId = e.target.value;
                    setYearId(nextId);
                    const chosen = years.find((y) => y.id === nextId);
                    if (chosen) {
                      setEffectiveFrom(chosen.startDate);
                      setEffectiveTo(chosen.endDate);
                      setError(null);
                    }
                  }}
                  className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]"
                  style={inputStyle}
                >
                  <option value="">Select academic year...</option>
                  {years.map((y) => <option key={y.id} value={y.id}>{y.yearLabel}</option>)}
                </select>
              </div>
              <div className="space-y-1">
                <label htmlFor="draft-dept" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  Department
                </label>
                <select id="draft-dept" required value={deptId} onChange={(e) => setDeptId(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle}>
                  <option value="">Select department...</option>
                  {depts.map((d) => <option key={d.id} value={d.id}>{d.code} — {d.name}</option>)}
                </select>
              </div>
              <div className="space-y-1">
                <label htmlFor="draft-sem" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  Semester
                </label>
                <select id="draft-sem" required value={semId} onChange={(e) => setSemId(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle}>
                  <option value="">Select semester...</option>
                  {sems.map((s) => <option key={s.id} value={s.id}>Semester {s.semesterNumber}</option>)}
                </select>
              </div>
              <div className="space-y-1">
                <label htmlFor="draft-sec" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  Section
                </label>
                <select id="draft-sec" required value={secId} onChange={(e) => setSecId(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle}>
                  <option value="">Select section...</option>
                  {secs.map((sec) => (
                    <option key={sec.id} value={sec.id}>{sec.departmentCode} Sem {sec.semesterNumber} Sec {sec.sectionName}</option>
                  ))}
                </select>
              </div>
              <div className="space-y-1">
                <label htmlFor="draft-from" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  Effective From
                </label>
                <input id="draft-from" required type="date" value={effectiveFrom} onChange={(e) => { setEffectiveFrom(e.target.value); setError(null); }} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle} />
              </div>
              <div className="space-y-1">
                <label htmlFor="draft-to" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  Effective To
                </label>
                <input id="draft-to" required type="date" value={effectiveTo} onChange={(e) => { setEffectiveTo(e.target.value); setError(null); }} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle} />
              </div>
            </div>
            <button type="submit" disabled={submitting || !yearId || !deptId || !semId || !secId} className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2.5 text-xs font-semibold text-white min-h-[44px] disabled:opacity-40" style={{ backgroundColor: 'var(--brand-primary)' }}>
              <Plus className="h-3.5 w-3.5" /> Create Draft
            </button>
          </form>
        )}

        {detail && (
          <>
            <div className="bento-card p-4 sm:p-5 flex flex-col lg:flex-row lg:items-center justify-between gap-4 print:hidden">
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="text-base sm:text-lg font-bold" style={{ color: 'var(--text-primary)' }}>
                    {detail.summary.departmentCode} · {detail.summary.academicYearLabel} · Sem {detail.summary.semesterNumber} · Section {detail.summary.sectionName}
                  </h2>
                  <TimetableVersionBadge status={detail.summary.status} version={detail.summary.versionNumber} />
                </div>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  Effective {detail.summary.effectiveFrom} to {detail.summary.effectiveTo} · {detail.entries.length} scheduled class(es)
                </p>
                {detail.summary.status === 'ARCHIVED' && (
                  <p className="text-xs font-medium" style={{ color: 'var(--status-warning)' }}>
                    Archived{detail.summary.archivedBy ? ` by ${detail.summary.archivedBy}` : ''}
                    {detail.summary.archivedAt ? ` on ${new Date(detail.summary.archivedAt).toLocaleDateString()}` : ''}
                    {detail.summary.archiveReason ? ` · Reason: ${detail.summary.archiveReason}` : ''}
                  </p>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <a
                  href={`${getApiBaseUrl()}/admin/timetables/${detail.summary.id}/export/csv`}
                  className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium min-h-[44px] sm:min-h-0"
                  style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  <Download className="h-3.5 w-3.5" /> CSV
                </a>
                <a
                  href={`${getApiBaseUrl()}/admin/timetables/${detail.summary.id}/export/xlsx`}
                  className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium min-h-[44px] sm:min-h-0"
                  style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  <Download className="h-3.5 w-3.5" /> Excel
                </a>
                <button
                  type="button"
                  onClick={() => window.print()}
                  className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-medium min-h-[44px] sm:min-h-0"
                  style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                >
                  <Printer className="h-3.5 w-3.5" /> Print
                </button>

                {detail.summary.status === 'DRAFT' && (
                  <>
                    <button
                      type="button"
                      onClick={() => void onValidate()}
                      className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      <ShieldAlert className="h-3.5 w-3.5" /> Validate
                    </button>
                    <button
                      type="button"
                      disabled={publishDisabled}
                      title={detail.entries.length === 0 ? 'Add at least one class before publishing' : 'Publish timetable'}
                      onClick={() => void onPublish()}
                      className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white min-h-[44px] sm:min-h-0 disabled:opacity-40"
                      style={{ backgroundColor: 'var(--brand-primary)' }}
                    >
                      <CheckCircle2 className="h-3.5 w-3.5" /> Publish Timetable
                    </button>
                    <button
                      type="button"
                      disabled={!canDeleteDraft || submitting}
                      title={
                        canDeleteDraft
                          ? 'Permanently delete unused draft'
                          : 'Draft has dependent records and cannot be permanently deleted'
                      }
                      onClick={() => setPendingAction({ type: 'delete-draft' })}
                      className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0 disabled:opacity-40"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                    >
                      <Trash2 className="h-3.5 w-3.5" /> Delete Draft
                    </button>
                  </>
                )}

                {detail.summary.status === 'PUBLISHED' && (
                  <>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => setPendingAction({ type: 'replace' })}
                      className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white min-h-[44px] sm:min-h-0"
                      style={{ backgroundColor: 'var(--brand-primary)' }}
                    >
                      <Replace className="h-3.5 w-3.5" /> Replace with New Version
                    </button>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => setPendingAction({ type: 'archive' })}
                      className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold min-h-[44px] sm:min-h-0"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-warning)' }}
                    >
                      <Archive className="h-3.5 w-3.5" /> Archive Timetable
                    </button>
                  </>
                )}

                {detail.summary.status === 'ARCHIVED' && (
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() => setPendingAction({ type: 'replace' })}
                    className="inline-flex items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold text-white min-h-[44px] sm:min-h-0"
                    style={{ backgroundColor: 'var(--brand-primary)' }}
                  >
                    <Plus className="h-3.5 w-3.5" /> Create New Draft from Version
                  </button>
                )}
              </div>
            </div>

            {detail.summary.status === 'DRAFT' && (
              <form onSubmit={(e) => void onSaveDraftDates(e)} className="bento-card p-4 sm:p-5 space-y-3 print:hidden">
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Edit Draft Dates
                </h3>
                <div className="flex flex-col sm:flex-row sm:items-end gap-3">
                  <div className="space-y-1 flex-1">
                    <label htmlFor="edit-draft-from" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                      Effective From
                    </label>
                    <input
                      id="edit-draft-from"
                      type="date"
                      required
                      value={draftFrom}
                      onChange={(e) => setDraftFrom(e.target.value)}
                      className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]"
                      style={inputStyle}
                    />
                  </div>
                  <div className="space-y-1 flex-1">
                    <label htmlFor="edit-draft-to" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                      Effective To
                    </label>
                    <input
                      id="edit-draft-to"
                      type="date"
                      required
                      value={draftTo}
                      onChange={(e) => setDraftTo(e.target.value)}
                      className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]"
                      style={inputStyle}
                    />
                  </div>
                  <button
                    type="submit"
                    disabled={submitting || !draftFrom || !draftTo}
                    className="inline-flex items-center justify-center gap-1.5 rounded-xl border px-4 py-2 text-xs font-semibold min-h-[44px] disabled:opacity-40"
                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                  >
                    <Save className="h-3.5 w-3.5" /> Save Dates
                  </button>
                </div>
              </form>
            )}

            {detail.summary.status === 'DRAFT' && hasMissingPrerequisites && (
              <div className="bento-card p-5 space-y-3 print:hidden" style={{ borderColor: 'var(--status-warning)' }}>
                <div className="flex items-center gap-2 text-sm font-semibold" style={{ color: 'var(--status-warning)' }}>
                  <AlertCircle className="h-4 w-4" />
                  Setup Required Before Adding Classes
                </div>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  This draft ({detail.summary.departmentCode} · {detail.summary.academicYearLabel} · Sem {detail.summary.semesterNumber} · Section {detail.summary.sectionName}) needs the following prerequisite records:
                </p>
                <ul className="space-y-1.5 text-xs" style={{ color: 'var(--text-primary)' }}>
                  {missingPeriods && (
                    <li className="flex flex-wrap items-center justify-between gap-2">
                      <span>No active teaching periods are configured.</span>
                      <Link to="/admin/periods" className="font-semibold underline" style={{ color: 'var(--brand-primary)' }}>
                        Configure Periods &amp; Breaks →
                      </Link>
                    </li>
                  )}
                  {missingAssignments && (
                    <li className="flex flex-wrap items-center justify-between gap-2">
                      <span>No active faculty assignments exist for {detail.summary.departmentCode} Sem {detail.summary.semesterNumber} Section {detail.summary.sectionName}.</span>
                      <Link to="/admin/assignments" className="font-semibold underline" style={{ color: 'var(--brand-primary)' }}>
                        Create Faculty Assignments →
                      </Link>
                    </li>
                  )}
                  {missingRooms && (
                    <li className="flex flex-wrap items-center justify-between gap-2">
                      <span>No active classrooms or laboratories are configured.</span>
                      <Link to="/admin/classrooms" className="font-semibold underline" style={{ color: 'var(--brand-primary)' }}>
                        Configure Classrooms →
                      </Link>
                    </li>
                  )}
                </ul>
              </div>
            )}

            {detail.summary.status === 'DRAFT' && (
              <form onSubmit={(e) => void onSaveEntry(e)} className="bento-card p-4 sm:p-5 space-y-4 print:hidden">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                    {editingEntryId ? 'Edit Scheduled Class' : 'Add Class to Draft'}
                  </h3>
                  {editingEntryId ? (
                    <button
                      type="button"
                      onClick={cancelEditingEntry}
                      className="text-xs font-semibold underline"
                      style={{ color: 'var(--text-secondary)' }}
                    >
                      Cancel Edit
                    </button>
                  ) : detail.entries.length === 0 ? (
                    <span className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                      Publish Timetable is disabled until at least one class is added.
                    </span>
                  ) : null}
                </div>

                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
                  <div className="space-y-1">
                    <label htmlFor="entry-day" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                      Day of Week
                    </label>
                    <select id="entry-day" value={dayOfWeek} onChange={(e) => setDayOfWeek(e.target.value as DayOfWeek)} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle}>
                      {TEACHING_DAYS.map((d) => <option key={d} value={d}>{d}</option>)}
                    </select>
                  </div>

                  <div className="space-y-1">
                    <label htmlFor="entry-period" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                      Period
                    </label>
                    <select id="entry-period" value={periodId} onChange={(e) => setPeriodId(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle}>
                      <option value="">
                        {missingPeriods ? 'No active teaching periods' : 'Select period...'}
                      </option>
                      {periods.map((p) => (
                        <option key={p.id} value={p.id}>
                          {p.label} ({p.startTime.slice(0, 5)}–{p.endTime.slice(0, 5)})
                        </option>
                      ))}
                    </select>
                  </div>

                  <div className="space-y-1">
                    <label htmlFor="entry-assignment" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                      Subject &amp; Lecturer
                    </label>
                    <select id="entry-assignment" value={assignmentId} onChange={(e) => setAssignmentId(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle}>
                      <option value="">
                        {missingAssignments ? 'No eligible faculty assignments' : 'Select subject & lecturer...'}
                      </option>
                      {assignments.map((a) => (
                        <option key={a.id} value={a.id}>
                          {a.subjectCode} · {a.facultyId} ({a.teacherName})
                        </option>
                      ))}
                    </select>
                  </div>

                  <div className="space-y-1">
                    <label htmlFor="entry-classroom" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                      Classroom
                    </label>
                    <select id="entry-classroom" value={classroomId} onChange={(e) => setClassroomId(e.target.value)} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle}>
                      <option value="">
                        {missingRooms ? 'No active classrooms' : 'Select classroom...'}
                      </option>
                      {rooms.map((r) => (
                        <option key={r.id} value={r.id}>
                          {r.roomCode} ({r.roomType})
                        </option>
                      ))}
                    </select>
                  </div>

                  <div className="space-y-1">
                    <label htmlFor="entry-type" className="block text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                      Class / Activity Type
                    </label>
                    <select id="entry-type" value={classType} onChange={(e) => setClassType(e.target.value as ClassType)} className="w-full rounded-xl border px-3 py-2 text-sm min-h-[44px]" style={inputStyle}>
                      {CLASS_TYPE_OPTIONS.map((ct) => (
                        <option key={ct} value={ct}>{ct.replaceAll('_', ' ')}</option>
                      ))}
                    </select>
                  </div>
                </div>

                {ACTIVITY_CLASS_TYPES.includes(classType) && !assignmentId && (
                  <label className="flex items-center gap-2 text-xs cursor-pointer" style={{ color: 'var(--text-primary)' }}>
                    <input
                      type="checkbox"
                      checked={confirmNoFaculty}
                      onChange={(e) => setConfirmNoFaculty(e.target.checked)}
                      className="h-4 w-4 rounded"
                    />
                    <span>Confirm scheduling this {classType.replaceAll('_', ' ')} without faculty (only if permitted by institutional policy)</span>
                  </label>
                )}

                <div className="flex flex-wrap items-center gap-3">
                  <button
                    type="submit"
                    disabled={addDisabled}
                    className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2.5 text-xs font-semibold text-white min-h-[44px] disabled:opacity-40"
                    style={{ backgroundColor: 'var(--brand-primary)' }}
                  >
                    {editingEntryId ? <Save className="h-3.5 w-3.5" /> : <Plus className="h-3.5 w-3.5" />}
                    {editingEntryId ? 'Save Class Changes' : 'Add Class'}
                  </button>
                  {addDisabledReason && (
                    <span className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                      {addDisabledReason}
                    </span>
                  )}
                </div>
              </form>
            )}

            <WeeklyTimetableGrid periods={detail.periods} slots={gridSlots} />

            {detail.summary.status === 'DRAFT' && detail.entries.length > 0 && (
              <div className="bento-card p-4 sm:p-5 space-y-2 print:hidden">
                <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  Draft Entries ({detail.entries.length})
                </h3>
                {detail.entries.map((e) => (
                  <div key={e.id} className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--border-subtle)' }}>
                    <span style={{ color: 'var(--text-primary)' }}>
                      <strong>{e.dayOfWeek}</strong> · {e.periodLabel} ({(e.blockStartTime ?? e.startTime).slice(0, 5)}–{(e.blockEndTime ?? e.endTime).slice(0, 5)}) · {e.subjectCode} ·{' '}
                      {e.facultyId || (e.facultyExemptConfirmed ? 'No faculty (Policy confirmed)' : 'Unassigned')}
                      {e.coFacultyLabels && e.coFacultyLabels.length > 0 ? ` + ${e.coFacultyLabels.join(' + ')}` : ''} · {e.roomCode} ({e.classType.replaceAll('_', ' ')})
                    </span>
                    <div className="flex items-center gap-2 shrink-0">
                      <button
                        type="button"
                        onClick={() => startEditingEntry(e)}
                        className="inline-flex items-center gap-1 rounded-lg border px-2.5 py-1.5 min-h-[40px] sm:min-h-0"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                      >
                        <Pencil className="h-3.5 w-3.5" /> Edit
                      </button>
                      <button
                        type="button"
                        onClick={() => setPendingAction({ type: 'delete-entry', entry: e })}
                        className="inline-flex items-center gap-1 rounded-lg border px-2.5 py-1.5 min-h-[40px] sm:min-h-0"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                      >
                        <Trash2 className="h-3.5 w-3.5" /> Remove
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}

            {versions.length > 0 && (
              <div className="bento-card p-4 sm:p-5 space-y-3 print:hidden">
                <div className="flex items-center gap-2">
                  <History className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                  <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                    Version History ({versions.length}) — {detail.summary.departmentCode} Sem {detail.summary.semesterNumber} Section {detail.summary.sectionName}
                  </h3>
                </div>
                <div className="space-y-2">
                  {versions.map((v) => {
                    const isCurrent = v.id === detail.summary.id;
                    return (
                      <div
                        key={v.id}
                        className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 rounded-xl border p-3 text-xs"
                        style={{
                          borderColor: isCurrent ? 'var(--brand-primary)' : 'var(--border-subtle)',
                          backgroundColor: isCurrent ? 'var(--brand-soft)' : 'transparent',
                        }}
                      >
                        <div className="space-y-0.5">
                          <div className="flex flex-wrap items-center gap-2">
                            <TimetableVersionBadge status={v.status} version={v.versionNumber} />
                            {isCurrent && (
                              <span className="font-semibold" style={{ color: 'var(--brand-primary)' }}>
                                Viewing Now
                              </span>
                            )}
                            <span style={{ color: 'var(--text-primary)' }}>
                              {v.effectiveFrom} to {v.effectiveTo} · {v.entryCount} class(es)
                            </span>
                          </div>
                          {v.archiveReason && (
                            <p style={{ color: 'var(--text-secondary)' }}>
                              Archived{v.archivedBy ? ` by ${v.archivedBy}` : ''}: {v.archiveReason}
                            </p>
                          )}
                        </div>
                        {!isCurrent && (
                          <Link
                            to={`/admin/timetable/${v.id}`}
                            className="inline-flex items-center justify-center rounded-lg border px-3 py-1.5 font-semibold min-h-[40px] sm:min-h-0 shrink-0"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                          >
                            {v.status === 'DRAFT' ? 'Open Draft' : 'View Version'}
                          </Link>
                        )}
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </>
        )}
      </div>

      <ConfirmActionDialog
        open={pendingAction !== null}
        busy={submitting}
        variant={
          pendingAction?.type === 'delete-entry' || pendingAction?.type === 'delete-draft'
            ? 'danger'
            : pendingAction?.type === 'archive' || pendingAction?.type === 'publish-replace'
              ? 'warning'
              : 'primary'
        }
        title={
          pendingAction?.type === 'delete-entry'
            ? 'Remove Scheduled Class?'
            : pendingAction?.type === 'delete-draft'
              ? `Delete Draft Timetable v${detail?.summary.versionNumber ?? ''}?`
              : pendingAction?.type === 'archive'
                ? `Archive Published Timetable v${detail?.summary.versionNumber ?? ''}?`
                : pendingAction?.type === 'replace'
                  ? `Replace Published Timetable v${detail?.summary.versionNumber ?? ''}?`
                  : pendingAction?.type === 'publish-replace'
                    ? 'Replace Existing Published Timetable?'
                    : ''
        }
        description={
          pendingAction?.type === 'delete-entry'
            ? `Remove ${pendingAction.entry.dayOfWeek} · ${pendingAction.entry.periodLabel} (${pendingAction.entry.subjectCode}) from this draft?`
            : pendingAction?.type === 'delete-draft'
              ? 'This permanently deletes this unused draft and its draft class entries. Historical attendance, marks, faculty assignments, and student records are never touched.'
              : pendingAction?.type === 'archive'
                ? 'Archiving removes this schedule from active student and teacher views while preserving all version history, classes, attendance records, marks, and audit logs.'
                : pendingAction?.type === 'replace'
                  ? 'Creates a new editable DRAFT linked to this version. This published timetable remains live until you publish the replacement.'
                  : pendingAction?.type === 'publish-replace'
                    ? `${pendingAction.overlapMessage} Confirming below will atomically archive the previous published version (preserving all historical attendance and marks) and publish this new version.`
                    : ''
        }
        confirmLabel={
          pendingAction?.type === 'delete-entry'
            ? 'Confirm Remove'
            : pendingAction?.type === 'delete-draft'
              ? 'Confirm Delete Draft'
              : pendingAction?.type === 'archive'
                ? 'Confirm Archive'
                : pendingAction?.type === 'replace'
                  ? 'Create Replacement Draft'
                  : 'Archive Previous & Publish'
        }
        noteLabel={
          pendingAction?.type === 'archive' || pendingAction?.type === 'publish-replace'
            ? 'Archive reason (optional)'
            : undefined
        }
        notePlaceholder={
          pendingAction?.type === 'publish-replace'
            ? 'e.g., Replaced with updated timetable revision'
            : 'e.g., Term completed / schedule revised'
        }
        checkboxLabel={
          pendingAction?.type === 'replace'
            ? 'Copy existing scheduled classes into the new draft'
            : undefined
        }
        defaultCheckboxChecked
        onConfirm={executePendingAction}
        onCancel={() => setPendingAction(null)}
      />
    </AuthenticatedShell>
  );
}
