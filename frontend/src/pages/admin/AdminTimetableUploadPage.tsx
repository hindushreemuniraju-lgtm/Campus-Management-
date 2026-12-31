import { useCallback, useEffect, useMemo, useState, type DragEvent, type FormEvent } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import {
  AlertTriangle,
  CheckCircle2,
  Download,
  FileImage,
  FileText,
  FileUp,
  Plus,
  RefreshCw,
  Sparkles,
  Trash2,
  XCircle,
} from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { ADMIN_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { ConflictAlert } from '../../components/timetable/TimetableGrid';
import { ConfirmActionDialog } from '../../components/timetable/ConfirmActionDialog';
import { useAuth } from '../../context/authContextValue';
import { apiRequest, getApiBaseUrl } from '../../services/apiClient';
import type { PageResponse } from '../../types/auth';
import {
  ACTIVITY_CLASS_TYPES,
  CLASS_TYPE_OPTIONS,
  SUBJECT_TYPE_OPTIONS,
  TEACHING_DAYS,
  type ActivityPolicyDto,
  type ActivityWithoutFacultyDto,
  type AutoResolveApplyResultDto,
  type AutoResolvePreviewDto,
  type ClassType,
  type ClassroomDto,
  type DayOfWeek,
  type ImportEntryDto,
  type ImportJobDetailDto,
  type ImportJobSummaryDto,
  type PeriodDto,
  type PeriodTimingMismatchDto,
  type SubjectTimingIssueDto,
  type SubjectType,
  type TimetableSummaryDto,
  type TimetableUploadPreviewDto,
  type UnresolvedItemDto,
} from '../../types/timetable';

function looksLikeTimeRange(val: string | null | undefined): boolean {
  if (!val) return false;
  const t = val.trim();
  return /^\d{1,2}[:.]\d{2}\s*(?:a\.?m\.?|p\.?m\.?)?\s*(?:[-–—~]|to)+\s*\d{1,2}[:.]\d{2}\s*(?:a\.?m\.?|p\.?m\.?)?$/i.test(t);
}

function isPlaceholderFacultyLabel(val: string | null | undefined): boolean {
  if (!val) return true;
  const inner = val.trim().replace(/^\((.*)\)$/, '$1').trim().toLowerCase();
  if (!inner) return true;
  return (
    inner === 'missing faculty'
    || inner.startsWith('no faculty listed')
    || inner === 'no faculty'
    || inner === 'faculty missing'
    || inner === 'unassigned'
    || inner === 'none'
    || inner === 'n/a'
    || inner === 'na'
    || inner === 'tbd'
    || inner === 'tba'
    || inner === '-'
    || inner === '—'
  );
}

function stripHonorific(val: string): string {
  return val.trim().replace(/^(?:dr|mr|mrs|ms|prof)\.?\s+/i, '').trim();
}

function normalizeToken(val: string): string {
  return val.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
}

function splitFacultyTokens(raw: string | null | undefined): string[] {
  if (!raw) return [];
  const seen = new Set<string>();
  const out: string[] = [];
  for (const part of raw.split('+')) {
    const trimmed = part.trim();
    if (!trimmed || isPlaceholderFacultyLabel(trimmed)) continue;
    const norm = normalizeToken(trimmed);
    if (norm && !seen.has(norm)) {
      seen.add(norm);
      out.push(trimmed);
    }
  }
  return out;
}

/**
 * Classifies a subject into the backend SubjectType enum strictly from its code/name.
 * Never infers LABORATORY from slot span or timetable classType alone (e.g. 1BCS304 Operating Systems is THEORY).
 */
function inferSubjectType(code: string, name: string): SubjectType {
  const combined = `${code} ${name}`.trim();
  if (/\bPROJECT\b/i.test(combined)) return 'PROJECT';
  if (/\b(LAB|LABORATORY|PRACTICAL)\b/i.test(combined)) return 'LABORATORY';
  if (/COUNSEL|ACTVITY|ACTIVITY|LIBRARY|SPORTS|MENTOR|CLUB/i.test(combined)) return 'ELECTIVE';
  return 'THEORY';
}

function timeToMinutes(t: string | null | undefined): number | null {
  if (!t) return null;
  const parts = t.split(':');
  if (parts.length < 2) return null;
  const h = Number(parts[0]);
  const m = Number(parts[1]);
  if (!Number.isFinite(h) || !Number.isFinite(m)) return null;
  return h * 60 + m;
}

function isMultiPeriodMismatch(m: PeriodTimingMismatchDto): boolean {
  const cfgStart = timeToMinutes(m.configuredStartTime);
  const cfgEnd = timeToMinutes(m.configuredEndTime);
  const docStart = timeToMinutes(m.extractedStartTime);
  const docEnd = timeToMinutes(m.extractedEndTime);
  if (cfgStart === null || cfgEnd === null || docStart === null || docEnd === null) return false;
  const cfgMins = cfgEnd - cfgStart;
  const docMins = docEnd - docStart;
  return cfgMins > 0 && docMins >= 95 && docMins >= Math.round(cfgMins * 1.6);
}

interface AcademicYearOpt { id: string; yearLabel: string; startDate: string; endDate: string; }
interface DeptOpt { id: string; code: string; name: string; }
interface SemOpt { id: string; semesterNumber: number; }
interface SecOpt { id: string; departmentCode: string; semesterNumber: number; sectionName: string; }
interface SubjectOpt { id: string; code: string; name: string; subjectType?: SubjectType; }
interface SubjectCandidate {
  key: string;
  status: 'EXISTING' | 'NEW_DETECTED' | 'UNCERTAIN_OCR' | 'NEEDS_VERIFICATION';
  subjectId: string | null;
  rawLabel: string;
  code: string;
  name: string;
  suggestedType: SubjectType;
  isNonTeachingActivity: boolean;
  associatedFacultyLabels: string[];
  occurrenceCount: number;
  confidenceNote: string | null;
}
interface InlineSubjectDraft {
  code: string;
  name: string;
  credits: number;
  subjectType: SubjectType;
}
interface TeacherOpt {
  id: string;
  facultyId: string;
  firstName: string;
  lastName: string;
  email: string;
  departmentCode: string;
  designation: string;
  accountStatus: string;
}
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
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const linkedJobIdParam = searchParams.get('importJobId');

  const [mode, setMode] = useState<'intelligent' | 'spreadsheet'>('intelligent');

  const [years, setYears] = useState<AcademicYearOpt[]>([]);
  const [depts, setDepts] = useState<DeptOpt[]>([]);
  const [sems, setSems] = useState<SemOpt[]>([]);
  const [secs, setSecs] = useState<SecOpt[]>([]);
  const [periods, setPeriods] = useState<PeriodDto[]>([]);
  const [classrooms, setClassrooms] = useState<ClassroomDto[]>([]);
  const [subjects, setSubjects] = useState<SubjectOpt[]>([]);
  const [teachers, setTeachers] = useState<TeacherOpt[]>([]);
  const [assignments, setAssignments] = useState<AssignmentOpt[]>([]);

  const [yearId, setYearId] = useState('');
  const [deptId, setDeptId] = useState('');
  const [semId, setSemId] = useState('');
  const [secId, setSecId] = useState('');
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [effectiveTo, setEffectiveTo] = useState('');
  const [jobContextFrom, setJobContextFrom] = useState('');
  const [jobContextTo, setJobContextTo] = useState('');
  const [jobDateConfirmOpen, setJobDateConfirmOpen] = useState(false);
  const [selectedPages, setSelectedPages] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [dragOver, setDragOver] = useState(false);
  const [previewZoom, setPreviewZoom] = useState(1);
  const [rotationDegrees, setRotationDegrees] = useState(0);
  const [cropPreset, setCropPreset] = useState<'full' | 'table-center' | 'upper-half'>('full');

  const [jobDetail, setJobDetail] = useState<ImportJobDetailDto | null>(null);
  const [recentJobs, setRecentJobs] = useState<ImportJobSummaryDto[]>([]);
  const [discardTargetJob, setDiscardTargetJob] = useState<{ id: string; filename: string; status: string } | null>(null);
  const [editingEntry, setEditingEntry] = useState<ImportEntryDto | null>(null);
  const [editDay, setEditDay] = useState<DayOfWeek>('MONDAY');
  const [editPeriodId, setEditPeriodId] = useState('');
  const [editSubjectId, setEditSubjectId] = useState('');
  const [editAssignmentId, setEditAssignmentId] = useState('');
  const [editAdditionalFacultyIds, setEditAdditionalFacultyIds] = useState<string[]>([]);
  const [editConfirmNoFaculty, setEditConfirmNoFaculty] = useState(false);
  const [editConfirmPeriodTiming, setEditConfirmPeriodTiming] = useState(false);
  const [activityPolicies, setActivityPolicies] = useState<ActivityPolicyDto[]>([]);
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

  // Phase 6.4 Grouped Resolution & Inline Academic Registration
  const [bulkTargets, setBulkTargets] = useState<Record<string, string>>({});
  const [bulkAliases, setBulkAliases] = useState<Record<string, boolean>>({});
  const [assignTeacherPick, setAssignTeacherPick] = useState<Record<string, string>>({});
  const [assignSaveAlias, setAssignSaveAlias] = useState<Record<string, boolean>>({});
  const [activityTeacherPick, setActivityTeacherPick] = useState<Record<string, string>>({});
  const [activityAssignPick, setActivityAssignPick] = useState<Record<string, string>>({});
  const [autoPreview, setAutoPreview] = useState<AutoResolvePreviewDto | null>(null);
  const [autoLoading, setAutoLoading] = useState(false);
  const [autoShowEntries, setAutoShowEntries] = useState(false);
  const [autoConfirmActivitySubjects, setAutoConfirmActivitySubjects] = useState(true);
  const [autoConfirmNoFacultyActivities, setAutoConfirmNoFacultyActivities] = useState(true);
  const [autoConfirmInitialOrder, setAutoConfirmInitialOrder] = useState(true);
  const [autoConfirmPeriodUpdates, setAutoConfirmPeriodUpdates] = useState(true);
  const [autoFreshAnalysis, setAutoFreshAnalysis] = useState(false);
  const [autoReplaceStaleAdmin, setAutoReplaceStaleAdmin] = useState(false);
  const [autoShowDiffs, setAutoShowDiffs] = useState(true);
  const [autoResult, setAutoResult] = useState<AutoResolveApplyResultDto | null>(null);
  const [subjectNameFixes, setSubjectNameFixes] = useState<Record<string, string>>({});
  const [regModal, setRegModal] = useState<UnresolvedItemDto | null>(null);
  const [regConfirmed, setRegConfirmed] = useState(false);
  const [regSubjCode, setRegSubjCode] = useState('');
  const [regSubjName, setRegSubjName] = useState('');
  const [regSubjCredits, setRegSubjCredits] = useState(4);
  const [regSubjType, setRegSubjType] = useState<SubjectType>('THEORY');
  const [regFacultyId, setRegFacultyId] = useState('');
  const [regFirstName, setRegFirstName] = useState('');
  const [regLastName, setRegLastName] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regMobile, setRegMobile] = useState('');
  const [regDesignation, setRegDesignation] = useState('Assistant Professor');
  const [regSelectedCandidateKeys, setRegSelectedCandidateKeys] = useState<string[]>([]);
  const [regSubjectSearch, setRegSubjectSearch] = useState('');
  const [regSubjectDrafts, setRegSubjectDrafts] = useState<Record<string, InlineSubjectDraft>>({});
  const [regSaveFacultyAlias, setRegSaveFacultyAlias] = useState(true);
  const [regExistingTeacherId, setRegExistingTeacherId] = useState('');
  const [editInlineSubjCode, setEditInlineSubjCode] = useState('');
  const [editInlineSubjName, setEditInlineSubjName] = useState('');
  const [editInlineSubjCredits, setEditInlineSubjCredits] = useState(4);
  const [editInlineSubjType, setEditInlineSubjType] = useState<SubjectType>('THEORY');
  const [bulkRegOpen, setBulkRegOpen] = useState(false);
  const [bulkRegSelected, setBulkRegSelected] = useState<Record<string, boolean>>({});
  const [bulkSubjCodes, setBulkSubjCodes] = useState<Record<string, string>>({});
  const [bulkSubjNames, setBulkSubjNames] = useState<Record<string, string>>({});
  const [bulkSubjTypes, setBulkSubjTypes] = useState<Record<string, SubjectType>>({});
  const [regRoomCode, setRegRoomCode] = useState('');
  const [regRoomName, setRegRoomName] = useState('');
  const [regBuilding, setRegBuilding] = useState('');
  const [regRoomType, setRegRoomType] = useState<'CLASSROOM' | 'LAB'>('CLASSROOM');
  const [regCapacity, setRegCapacity] = useState(60);
  const [regPeriodNum, setRegPeriodNum] = useState(1);
  const [regPeriodLabel, setRegPeriodLabel] = useState('');
  const [regStartTime, setRegStartTime] = useState('09:00');
  const [regEndTime, setRegEndTime] = useState('09:55');
  const [issuedActivationInfo, setIssuedActivationInfo] = useState<{ facultyId: string; token: string } | null>(null);

  const loadOptions = useCallback(async () => {
    try {
      const [y, d, sm, sc, pr, cl, sb, fa, tc, pol] = await Promise.all([
        apiRequest<AcademicYearOpt[]>('/admin/academic-years'),
        apiRequest<PageResponse<DeptOpt>>('/admin/departments?page=0&size=50'),
        apiRequest<SemOpt[]>('/admin/semesters'),
        apiRequest<SecOpt[]>('/admin/sections'),
        apiRequest<PeriodDto[]>('/admin/periods'),
        apiRequest<PageResponse<ClassroomDto>>('/admin/classrooms?active=true&page=0&size=100'),
        apiRequest<PageResponse<SubjectOpt>>('/admin/subjects?page=0&size=200'),
        apiRequest<PageResponse<AssignmentOpt>>('/admin/faculty-assignments?page=0&size=500'),
        apiRequest<PageResponse<TeacherOpt>>('/admin/teachers?page=0&size=500').catch(() => ({ content: [] as TeacherOpt[] })),
        apiRequest<ActivityPolicyDto[]>('/admin/timetables/activity-policies').catch(() => [] as ActivityPolicyDto[]),
      ]);
      setYears(y);
      setDepts(d.content ?? []);
      setSems(sm);
      setSecs(sc);
      setPeriods(pr.filter((p) => p.active && p.periodType === 'TEACHING'));
      setClassrooms(cl.content ?? []);
      setSubjects(sb.content ?? []);
      setAssignments(fa.content ?? []);
      setTeachers(tc.content ?? []);
      setActivityPolicies(Array.isArray(pol) ? pol : []);

      if (y.length > 0) {
        setYearId((prev) => prev || y[0].id);
        setEffectiveFrom((prev) => prev || y[0].startDate);
        setEffectiveTo((prev) => prev || y[0].endDate);
      }
      if ((d.content ?? []).length > 0) setDeptId((prev) => prev || d.content[0].id);
      if (sm.length > 0) setSemId((prev) => prev || sm[0].id);
      if (sc.length > 0) setSecId((prev) => prev || sc[0].id);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load academic options.');
    }
  }, []);

  const loadRecentJobs = useCallback(async () => {
    try {
      const res = await apiRequest<PageResponse<ImportJobSummaryDto>>('/admin/timetables/intelligent-import/jobs?page=0&size=15');
      setRecentJobs(res.content ?? []);
    } catch {
      // Keep page functional even if recent jobs call returns empty/unavailable in isolated tests
    }
  }, []);

  useEffect(() => {
    void loadOptions();
    void loadRecentJobs();
  }, [loadOptions, loadRecentJobs]);

  const selectedUploadYear = useMemo(
    () => years.find((y) => y.id === yearId) ?? null,
    [years, yearId],
  );
  const activeJobYear = useMemo(
    () => years.find((y) => y.id === (jobDetail?.job.academicYearId ?? yearId)) ?? null,
    [years, jobDetail?.job.academicYearId, yearId],
  );
  const jobDatesOutOfRange = useMemo(() => {
    if (!jobDetail || !activeJobYear) return false;
    const f = jobDetail.job.effectiveFrom;
    const t = jobDetail.job.effectiveTo;
    if (!f || !t) return true;
    return t < f || f < activeJobYear.startDate || t > activeJobYear.endDate;
  }, [jobDetail, activeJobYear]);

  const loadedJobId = jobDetail?.job.id ?? null;
  const loadedJobFrom = jobDetail?.job.effectiveFrom ?? null;
  const loadedJobTo = jobDetail?.job.effectiveTo ?? null;

  useEffect(() => {
    if (!loadedJobId) return;
    setJobContextFrom(loadedJobFrom ?? activeJobYear?.startDate ?? '');
    setJobContextTo(loadedJobTo ?? activeJobYear?.endDate ?? '');
    setJobDateConfirmOpen(false);
  }, [loadedJobId, loadedJobFrom, loadedJobTo, activeJobYear?.startDate, activeJobYear?.endDate]);

  useEffect(() => {
    const navState = location.state as { autoImportMessage?: string } | null;
    if (navState?.autoImportMessage) {
      setFeedback(navState.autoImportMessage);
    }
  }, [location.state]);

  useEffect(() => {
    if (!linkedJobIdParam) return;
    setMode('intelligent');
    void (async () => {
      try {
        const detail = await apiRequest<ImportJobDetailDto>(
          `/admin/timetables/intelligent-import/jobs/${linkedJobIdParam}`,
        );
        setJobDetail(detail);
        setError(null);
        await loadOptions();
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Unable to reload linked timetable import job.');
      }
    })();
  }, [linkedJobIdParam, loadOptions]);

  const subjectCandidates = useMemo<SubjectCandidate[]>(() => {
    const byKey = new Map<string, SubjectCandidate>();
    const dbById = new Map<string, SubjectCandidate>();

    for (const s of subjects) {
      const candidate: SubjectCandidate = {
        key: `DB:${s.id}`,
        status: 'EXISTING',
        subjectId: s.id,
        rawLabel: s.code,
        code: s.code,
        name: s.name,
        suggestedType: s.subjectType ?? inferSubjectType(s.code, s.name),
        isNonTeachingActivity: /COUNSEL|ACTVITY|ACTIVITY|LIBRARY|SPORTS|MENTOR|CLUB/i.test(s.name),
        associatedFacultyLabels: [],
        occurrenceCount: 0,
        confidenceNote: null,
      };
      byKey.set(candidate.key, candidate);
      dbById.set(s.id, candidate);
    }

    const hintByNorm = new Map<string, string>();
    for (const missing of jobDetail?.resolutionSummary?.missingSubjects ?? []) {
      if (missing.secondaryHint && !looksLikeTimeRange(missing.secondaryHint)) {
        hintByNorm.set(missing.rawValue.trim().toUpperCase(), missing.secondaryHint);
      }
    }

    for (const entry of jobDetail?.entries ?? []) {
      if (entry.breakSlot) continue;
      const raw = (entry.rawSubjectText ?? '').trim();
      // Split "+" co-faculty tokens individually and never attach placeholders
      const facTokens = splitFacultyTokens(entry.rawFacultyText);

      if (entry.subjectId && dbById.has(entry.subjectId)) {
        const existing = dbById.get(entry.subjectId)!;
        existing.occurrenceCount += 1;
        for (const fac of facTokens) {
          const normFac = normalizeToken(stripHonorific(fac));
          if (normFac && !existing.associatedFacultyLabels.some((f) => normalizeToken(stripHonorific(f)) === normFac)) {
            existing.associatedFacultyLabels.push(fac);
          }
        }
        if (entry.matchStatus === 'SUGGESTED_MATCH' && !entry.resolvedByAdmin) {
          existing.status = 'UNCERTAIN_OCR';
          existing.confidenceNote = entry.confidenceNote;
        }
        continue;
      }

      if (!raw || looksLikeTimeRange(raw)) continue;
      const norm = raw.toUpperCase();
      const ocrKey = `OCR:${norm}`;
      let candidate = byKey.get(ocrKey);
      if (!candidate) {
        const looksCode = /^[0-9A-Z]{2,6}[A-Z0-9]{2,6}$/i.test(raw) && /\d/.test(raw);
        const hint = hintByNorm.get(norm) ?? '';
        const isNonTeaching = /COUNSEL|ACTVITY|ACTIVITY|LIBRARY|SPORTS|MENTOR|CLUB/i.test(raw);
        const code = looksCode ? raw.toUpperCase() : '';
        const name = looksCode ? hint : raw;
        // Classify strictly from subject code/name (never infer LABORATORY from slot span or classType alone)
        const suggestedType: SubjectType = inferSubjectType(code || raw, name || hint);
        const status: SubjectCandidate['status'] =
          !code || !name || isNonTeaching
            ? 'NEEDS_VERIFICATION'
            : entry.matchStatus === 'SUGGESTED_MATCH'
              ? 'UNCERTAIN_OCR'
              : 'NEW_DETECTED';

        candidate = {
          key: ocrKey,
          status,
          subjectId: null,
          rawLabel: raw,
          code,
          name,
          suggestedType,
          isNonTeachingActivity: isNonTeaching,
          associatedFacultyLabels: [],
          occurrenceCount: 0,
          confidenceNote: entry.confidenceNote,
        };
        byKey.set(ocrKey, candidate);
      }
      candidate.occurrenceCount += 1;
      for (const fac of facTokens) {
        const normFac = normalizeToken(stripHonorific(fac));
        if (normFac && !candidate.associatedFacultyLabels.some((f) => normalizeToken(stripHonorific(f)) === normFac)) {
          candidate.associatedFacultyLabels.push(fac);
        }
      }
    }

    return Array.from(byKey.values());
  }, [subjects, jobDetail]);

  // Poll active intelligent import job while UPLOADED or PROCESSING
  const activeJobId = jobDetail?.job.id;
  const activeJobStatus = jobDetail?.job.jobStatus;

  const refreshActiveJob = useCallback(async (id: string) => {
    const res = await apiRequest<ImportJobDetailDto>(`/admin/timetables/intelligent-import/jobs/${id}`);
    setJobDetail(res);
    return res;
  }, []);

  useEffect(() => {
    if (!activeJobId || (activeJobStatus !== 'UPLOADED' && activeJobStatus !== 'PROCESSING')) {
      return;
    }
    let cancelled = false;
    let consecutiveFailures = 0;
    const timer = window.setInterval(() => {
      refreshActiveJob(activeJobId)
        .then(() => {
          consecutiveFailures = 0;
        })
        .catch((err) => {
          if (cancelled) return;
          consecutiveFailures += 1;
          if (consecutiveFailures >= 4) {
            setError(err instanceof Error ? err.message : 'Unable to refresh import job status. Use Refresh Status or Retry.');
          }
        });
    }, 1200);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, [activeJobId, activeJobStatus, refreshActiveJob]);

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
    setEditInlineSubjCode('');
    setEditInlineSubjName('');
    setEditInlineSubjCredits(4);
    setEditInlineSubjType('THEORY');
    setEditAssignmentId(entry.facultyAssignmentId ?? '');
    setEditAdditionalFacultyIds(entry.additionalFacultyAssignmentIds ?? []);
    setEditConfirmNoFaculty(Boolean(entry.facultyExemptConfirmed));
    setEditConfirmPeriodTiming(Boolean(entry.periodTimingConfirmed));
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
      let resolvedSubjectId: string | null = editSubjectId || null;
      if (editSubjectId.startsWith('OCR:')) {
        const candidate = subjectCandidates.find((c) => c.key === editSubjectId);
        const code = editInlineSubjCode.trim().toUpperCase();
        const name = editInlineSubjName.trim();
        if (!code || !name) {
          throw new Error('Verify and enter both Subject Code and Subject Name before applying an unregistered subject.');
        }
        if (looksLikeTimeRange(name)) {
          throw new Error('Subject name cannot be a period timing (e.g. 09:00-09:55).');
        }
        const existing = subjects.find((s) => s.code.toUpperCase() === code);
        if (existing) {
          resolvedSubjectId = existing.id;
        } else {
          const createdSubj = await apiRequest<{ id: string }>('/admin/subjects', {
            method: 'POST',
            body: JSON.stringify({ code, name, credits: editInlineSubjCredits, subjectType: editInlineSubjType }),
          });
          resolvedSubjectId = createdSubj.id;
        }
        if (candidate && candidate.rawLabel.toUpperCase() !== code) {
          await apiRequest('/admin/timetables/intelligent-import/aliases', {
            method: 'POST',
            body: JSON.stringify({ aliasType: 'SUBJECT', aliasText: candidate.rawLabel, targetId: resolvedSubjectId }),
          }).catch(() => undefined);
        }
        await loadOptions();
      }

      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/entries/${editingEntry.id}`,
        {
          method: 'PATCH',
          body: JSON.stringify({
            dayOfWeek: editDay,
            periodId: editPeriodId || null,
            subjectId: resolvedSubjectId,
            facultyAssignmentId: editAssignmentId || null,
            additionalFacultyAssignmentIds: editAdditionalFacultyIds,
            classroomId: editClassroomId || null,
            classType: editClassType,
            breakSlot: editBreak,
            spanPeriods: editSpan,
            confirmNoFaculty: !editAssignmentId && editConfirmNoFaculty,
            confirmPeriodTiming: editConfirmPeriodTiming,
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
      setError(null);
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
      setError(null);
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
      void loadRecentJobs();
    } catch (err) {
      setError(err instanceof Error ? err.message : `Failed to ${action} job.`);
    } finally {
      setSubmitting(false);
    }
  };

  const confirmDiscardJob = async () => {
    if (!discardTargetJob) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(`/admin/timetables/intelligent-import/jobs/${discardTargetJob.id}`, {
        method: 'DELETE',
      });
      if (jobDetail?.job.id === discardTargetJob.id) {
        setJobDetail(null);
      }
      setFeedback(`Discarded import "${discardTargetJob.filename}".`);
      setDiscardTargetJob(null);
      await loadRecentJobs();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to discard import job.');
      setDiscardTargetJob(null);
    } finally {
      setSubmitting(false);
    }
  };

  const handleRevalidate = async () => {
    if (!jobDetail) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/revalidate`,
        { method: 'POST' },
      );
      setJobDetail(updated);
      await loadOptions();
      setFeedback('Revalidated entries against latest academic records (without re-running OCR).');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to revalidate entries.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleBulkResolveAll = async () => {
    if (!jobDetail) return;
    const resolutions = Object.entries(bulkTargets)
      .filter(([, targetId]) => Boolean(targetId))
      .map(([key, targetId]) => {
        const idx = key.indexOf(':');
        const category = key.slice(0, idx);
        const rawValue = key.slice(idx + 1);
        return { category, rawValue, targetId, saveAlias: Boolean(bulkAliases[key]) };
      });
    if (resolutions.length === 0) {
      setError('Select at least one existing academic record dropdown before applying bulk resolutions.');
      return;
    }
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/bulk-resolve-all`,
        {
          method: 'POST',
          body: JSON.stringify({ resolutions, periodResolutions: [], confirmNoFacultyEntryIds: [] }),
        },
      );
      setJobDetail(updated);
      setBulkTargets({});
      setFeedback(`Applied ${resolutions.length} bulk resolution(s) without repeating OCR.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Bulk resolution failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleResolvePeriodMismatch = async (
    mismatch: PeriodTimingMismatchDto,
    action: 'UPDATE_PERIOD' | 'KEEP_CONFIGURED',
  ) => {
    if (!jobDetail) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/resolve-period-mismatch`,
        {
          method: 'POST',
          body: JSON.stringify({
            periodId: mismatch.periodId,
            action,
            newStartTime: action === 'UPDATE_PERIOD' ? mismatch.extractedStartTime : undefined,
            newEndTime: action === 'UPDATE_PERIOD' ? mismatch.extractedEndTime : undefined,
            affectedEntryIds: mismatch.affectedEntryIds,
          }),
        },
      );
      setJobDetail(updated);
      await loadOptions();
      setFeedback(
        action === 'UPDATE_PERIOD'
          ? `Updated ${mismatch.periodLabel} timing to ${mismatch.extractedStartTime.slice(0, 5)}–${mismatch.extractedEndTime.slice(0, 5)} and revalidated.`
          : `Confirmed keeping configured DB timing for ${mismatch.periodLabel}.`,
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to resolve period timing mismatch.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleCreateAssignments = async (
    items: Array<{ teacherId: string; subjectId: string; facultyToken: string; saveAlias: boolean }>,
  ) => {
    if (!jobDetail || items.length === 0) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/create-missing-assignments`,
        {
          method: 'POST',
          body: JSON.stringify({ items }),
        },
      );
      setJobDetail(updated);
      await loadOptions();
      setFeedback(`Created/verified ${items.length} faculty-subject assignment(s), refreshed dropdowns, and revalidated without repeating OCR.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create faculty-subject assignments.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleFixSubjectName = async (issue: SubjectTimingIssueDto) => {
    if (!jobDetail) return;
    const newName = (subjectNameFixes[issue.subjectId] ?? '').trim();
    if (!newName) {
      setError(`Enter the verified subject name for ${issue.subjectCode}.`);
      return;
    }
    if (looksLikeTimeRange(newName)) {
      setError(`Subject name for ${issue.subjectCode} cannot be a period timing.`);
      return;
    }
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      await apiRequest(`/admin/subjects/${issue.subjectId}`, {
        method: 'PATCH',
        body: JSON.stringify({ name: newName }),
      });
      await loadOptions();
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/revalidate`,
        { method: 'POST' },
      );
      setJobDetail(updated);
      setSubjectNameFixes((prev) => ({ ...prev, [issue.subjectId]: '' }));
      setFeedback(`Updated subject name for ${issue.subjectCode} to "${newName}" and revalidated.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update subject name.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmActivityWithoutFaculty = async (item: ActivityWithoutFacultyDto) => {
    if (!jobDetail || !item.allowWithoutFaculty) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/bulk-resolve-all`,
        {
          method: 'POST',
          body: JSON.stringify({
            confirmNoFacultyEntryIds: item.affectedEntryIds,
          }),
        },
      );
      setJobDetail(updated);
      setFeedback(`Confirmed ${item.subjectLabel} (${item.classType.replaceAll('_', ' ')}) without faculty per institutional policy and revalidated.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to confirm activity without faculty.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAssignActivityFaculty = async (item: ActivityWithoutFacultyDto) => {
    if (!jobDetail) return;
    const key = `${item.classType}::${item.subjectLabel}`;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      if (item.subjectId && activityTeacherPick[key]) {
        const updated = await apiRequest<ImportJobDetailDto>(
          `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/create-missing-assignments`,
          {
            method: 'POST',
            body: JSON.stringify({
              items: [
                {
                  teacherId: activityTeacherPick[key],
                  subjectId: item.subjectId,
                  facultyToken: '',
                  saveAlias: false,
                },
              ],
            }),
          },
        );
        setJobDetail(updated);
        await loadOptions();
        setActivityTeacherPick((prev) => ({ ...prev, [key]: '' }));
        setFeedback(`Assigned existing faculty to ${item.subjectLabel} and revalidated without creating dummy aliases.`);
        return;
      }
      const assignmentId = activityAssignPick[key];
      if (!assignmentId) {
        setError(`Select an existing faculty member or assignment for ${item.subjectLabel}.`);
        return;
      }
      let latest = jobDetail;
      for (const entryId of item.affectedEntryIds) {
        const entry = latest.entries.find((e) => e.id === entryId);
        if (!entry) continue;
        latest = await apiRequest<ImportJobDetailDto>(
          `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/entries/${entryId}`,
          {
            method: 'PATCH',
            body: JSON.stringify({
              dayOfWeek: entry.dayOfWeek,
              periodId: entry.periodId,
              subjectId: entry.subjectId ?? item.subjectId,
              facultyAssignmentId: assignmentId,
              additionalFacultyAssignmentIds: entry.additionalFacultyAssignmentIds ?? [],
              classroomId: entry.classroomId,
              classType: entry.classType ?? item.classType,
              breakSlot: false,
              spanPeriods: entry.spanPeriods,
              confirmNoFaculty: false,
              saveSubjectAlias: false,
              saveFacultyAlias: false,
            }),
          },
        );
      }
      setJobDetail(latest);
      setActivityAssignPick((prev) => ({ ...prev, [key]: '' }));
      setFeedback(`Assigned existing faculty to ${item.subjectLabel} and revalidated.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to assign existing faculty.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAutoResolvePreview = async (freshAnalysis = false) => {
    if (!jobDetail) return;
    setAutoLoading(true);
    setError(null);
    setFeedback(null);
    setAutoResult(null);
    try {
      const qs = freshAnalysis ? '?freshAnalysis=true' : '';
      const plan = await apiRequest<AutoResolvePreviewDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/auto-resolve/preview${qs}`,
        { method: 'POST', timeoutMs: 150000 },
      );
      setAutoPreview(plan);
      const hasDependentPeriodUpdate = plan.periods.some(
        (p) => p.action === 'UPDATE_TIMING' && p.dependentTimetableEntries > 0,
      );
      setAutoConfirmPeriodUpdates(!hasDependentPeriodUpdate);
      setAutoConfirmActivitySubjects(true);
      setAutoConfirmNoFacultyActivities(true);
      setAutoConfirmInitialOrder(true);
      setAutoFreshAnalysis(freshAnalysis || Boolean(plan.freshAnalysisUsed));
      setAutoReplaceStaleAdmin((plan.staleAdminEntriesToReplace ?? 0) > 0);
      setAutoShowDiffs((plan.replacedEntryDiffs ?? []).length > 0);
      setAutoShowEntries(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to prepare Auto Resolve preview.');
    } finally {
      setAutoLoading(false);
    }
  };

  const handleAutoResolveApply = async () => {
    if (!jobDetail || !autoPreview) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const approvedEntryIds = autoConfirmNoFacultyActivities
        ? autoPreview.activities
            .filter((a) => a.allowWithoutFaculty && !a.hasLegendFaculty)
            .flatMap((a) => a.affectedEntryIds)
        : [];
      const result = await apiRequest<AutoResolveApplyResultDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/auto-resolve/apply`,
        {
          method: 'POST',
          timeoutMs: 150000,
          body: JSON.stringify({
            applySubjectFixes: true,
            applyMissingSubjects: true,
            applyPeriods: true,
            applyPeriodUpdates: autoConfirmPeriodUpdates,
            applyClassrooms: true,
            applyAssignments: true,
            applyEntryCorrections: true,
            confirmPermittedActivitiesWithoutFaculty: autoConfirmNoFacultyActivities,
            confirmActivitySubjects: autoConfirmActivitySubjects,
            confirmInitialOrderMatches: autoConfirmInitialOrder,
            updateStaleAliasLabels: true,
            approvedEntryIdsWithConfirmedNoFaculty: approvedEntryIds,
            freshAnalysis: autoFreshAnalysis,
            replaceStaleAdminEntries: autoReplaceStaleAdmin,
          }),
        },
      );
      setAutoResult(result);
      setJobDetail(result.jobDetail);
      setAutoPreview(null);
      await loadOptions();
      setFeedback(
        `Auto Resolve applied: ${result.subjectsCreated} subject(s) created, ${result.subjectsUpdated} fixed, `
        + `${result.periodsCreated} period(s) created, ${result.periodsUpdated} updated, `
        + `${result.assignmentsCreated} assignment(s) created (${result.assignmentsReused} reused), `
        + `${result.entriesCorrected} slot(s) corrected, ${result.activitiesConfirmedWithoutFaculty} activity slot(s) confirmed. `
        + (result.remainingBlockers.length > 0
            ? `${result.remainingBlockers.length} genuine blocker(s) remain for review.`
            : 'All entries revalidated with zero blockers.'),
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to apply Auto Resolve plan.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleBulkLink = async (item: UnresolvedItemDto) => {
    if (!jobDetail) return;
    const key = `${item.category}:${item.rawValue}`;
    const targetId = bulkTargets[key];
    if (!targetId) {
      setError(`Select an existing ${item.category.toLowerCase()} before bulk-linking "${item.rawValue}".`);
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/bulk-resolve`,
        {
          method: 'POST',
          body: JSON.stringify({
            category: item.category,
            rawValue: item.rawValue,
            targetId,
            saveAlias: Boolean(bulkAliases[key]),
          }),
        },
      );
      setJobDetail(updated);
      setFeedback(`Bulk-resolved ${item.occurrenceCount} entry(s) for "${item.rawValue}".`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Bulk resolution failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const openRegModal = (item: UnresolvedItemDto) => {
    setRegModal(item);
    setRegConfirmed(false);
    setError(null);
    if (item.category === 'SUBJECT') {
      const looksCode = /[A-Z]{2,5}\d{2,4}/i.test(item.rawValue);
      const safeHint = item.secondaryHint && !looksLikeTimeRange(item.secondaryHint) ? item.secondaryHint : '';
      const code = looksCode ? item.rawValue.toUpperCase() : '';
      const name = looksCode ? safeHint : (looksLikeTimeRange(item.rawValue) ? '' : item.rawValue);
      const inferredType = inferSubjectType(code || item.rawValue, name);
      setRegSubjCode(code);
      setRegSubjName(name);
      setRegSubjCredits(inferredType === 'LABORATORY' ? 2 : 4);
      setRegSubjType(inferredType);
    } else if (item.category === 'FACULTY') {
      const isPlaceholder = isPlaceholderFacultyLabel(item.rawValue);
      setRegFacultyId('');
      const cleaned = isPlaceholder ? '' : stripHonorific(item.rawValue);
      const parts = cleaned ? cleaned.split(/\s+/) : [];
      setRegFirstName(parts[0] ?? '');
      setRegLastName(parts.slice(1).join(' ') || '');
      setRegEmail('');
      setRegMobile('');
      setRegDesignation('Assistant Professor');
      setRegSaveFacultyAlias(!isPlaceholder);
      setRegSubjectSearch('');

      // Preselect ONLY subjects genuinely associated with this exact (non-placeholder) teacher token
      const normFaculty = isPlaceholder ? '' : normalizeToken(cleaned);
      const matchedKeys: string[] = [];
      const drafts: Record<string, InlineSubjectDraft> = {};
      for (const candidate of subjectCandidates) {
        const isAssociated =
          normFaculty.length > 0
          && candidate.associatedFacultyLabels.some(
            (f) => !isPlaceholderFacultyLabel(f) && normalizeToken(stripHonorific(f)) === normFaculty,
          );
        if (isAssociated) {
          matchedKeys.push(candidate.key);
        }
        if (candidate.subjectId === null) {
          drafts[candidate.key] = {
            code: candidate.code,
            name: candidate.name,
            credits: candidate.suggestedType === 'LABORATORY' ? 2 : 4,
            subjectType: candidate.suggestedType,
          };
        }
      }
      setRegSelectedCandidateKeys(matchedKeys);
      setRegSubjectDrafts(drafts);

      // Detect matching existing teacher to prevent duplicate accounts
      const existingMatch = isPlaceholder
        ? undefined
        : teachers.find(
            (t) =>
              normalizeToken(`${t.firstName} ${t.lastName}`) === normFaculty
              || normalizeToken(t.facultyId) === normFaculty,
          );
      setRegExistingTeacherId(existingMatch ? existingMatch.id : '');
    } else if (item.category === 'CLASSROOM') {
      setRegRoomCode(item.rawValue);
      setRegRoomName(`Room ${item.rawValue}`);
      setRegBuilding('Main Block');
      setRegRoomType(item.rawValue.toUpperCase().includes('LAB') ? 'LAB' : 'CLASSROOM');
      setRegCapacity(60);
    } else if (item.category === 'PERIOD') {
      const numMatch = item.rawValue.match(/\d+/);
      const pNum = numMatch ? Number(numMatch[0]) : periods.length + 1;
      setRegPeriodNum(pNum);
      setRegPeriodLabel(`Period ${pNum}`);
      setRegStartTime(item.startTimeHint ? item.startTimeHint.slice(0, 5) : '09:00');
      setRegEndTime(item.endTimeHint ? item.endTimeHint.slice(0, 5) : '09:55');
    }
  };

  const toggleAssignSubject = (candidateKey: string) => {
    setRegSelectedCandidateKeys((prev) =>
      prev.includes(candidateKey) ? prev.filter((k) => k !== candidateKey) : [...prev, candidateKey],
    );
  };

  const resolveSelectedSubjectsForFaculty = async (): Promise<string[]> => {
    const resolvedIds: string[] = [];
    for (const key of regSelectedCandidateKeys) {
      const candidate = subjectCandidates.find((c) => c.key === key);
      if (!candidate) continue;
      if (candidate.subjectId) {
        resolvedIds.push(candidate.subjectId);
        continue;
      }
      const draft = regSubjectDrafts[key];
      const code = (draft?.code ?? candidate.code).trim().toUpperCase();
      const name = (draft?.name ?? candidate.name).trim();
      if (!code || !name) {
        throw new Error(`Verify and enter both Subject Code and Subject Name for "${candidate.rawLabel}" before confirming.`);
      }
      const existing = subjects.find((s) => s.code.toUpperCase() === code);
      let subjectId: string;
      if (existing) {
        subjectId = existing.id;
      } else {
        const created = await apiRequest<{ id: string }>('/admin/subjects', {
          method: 'POST',
          body: JSON.stringify({
            code,
            name,
            credits: draft?.credits ?? 4,
            subjectType: draft?.subjectType ?? candidate.suggestedType,
          }),
        });
        subjectId = created.id;
      }
      if (candidate.rawLabel.trim().toUpperCase() !== code) {
        await apiRequest('/admin/timetables/intelligent-import/aliases', {
          method: 'POST',
          body: JSON.stringify({
            aliasType: 'SUBJECT',
            aliasText: candidate.rawLabel,
            targetId: subjectId,
          }),
        }).catch(() => undefined);
      }
      resolvedIds.push(subjectId);
    }
    return resolvedIds;
  };

  const openBulkRegistration = () => {
    if (!jobDetail?.resolutionSummary) return;
    const summary = jobDetail.resolutionSummary;
    const selected: Record<string, boolean> = {};
    const codes: Record<string, string> = {};
    const names: Record<string, string> = {};
    const types: Record<string, SubjectType> = {};

    for (const item of summary.missingSubjects) {
      const key = `SUBJECT:${item.rawValue}`;
      selected[key] = true;
      const looksCode = /[A-Z]{2,5}\d{2,4}/i.test(item.rawValue);
      const safeHint = item.secondaryHint && !looksLikeTimeRange(item.secondaryHint) ? item.secondaryHint : '';
      const code = looksCode ? item.rawValue.toUpperCase() : '';
      const name = looksCode ? safeHint : (looksLikeTimeRange(item.rawValue) ? '' : item.rawValue);
      codes[key] = code;
      names[key] = name;
      types[key] = inferSubjectType(code || item.rawValue, name);
    }
    for (const item of summary.missingClassrooms) {
      selected[`CLASSROOM:${item.rawValue}`] = true;
    }
    for (const item of summary.missingPeriods) {
      selected[`PERIOD:${item.rawValue}`] = true;
    }

    setBulkRegSelected(selected);
    setBulkSubjCodes(codes);
    setBulkSubjNames(names);
    setBulkSubjTypes(types);
    setBulkRegOpen(true);
    setError(null);
  };

  const submitBulkRegistration = async (e: FormEvent) => {
    e.preventDefault();
    if (!jobDetail?.resolutionSummary) return;
    setSubmitting(true);
    setError(null);
    try {
      const summary = jobDetail.resolutionSummary;
      let registeredCount = 0;
      let linkedCount = 0;

      for (const item of summary.missingSubjects) {
        const key = `SUBJECT:${item.rawValue}`;
        if (!bulkRegSelected[key]) continue;
        const code = (bulkSubjCodes[key] ?? item.rawValue).trim().toUpperCase();
        const name = (bulkSubjNames[key] ?? item.rawValue).trim();
        if (!code || !name) continue;
        const existing = subjects.find((s) => s.code.toUpperCase() === code);
        if (existing) {
          await apiRequest(`/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/bulk-resolve`, {
            method: 'POST',
            body: JSON.stringify({ category: 'SUBJECT', rawValue: item.rawValue, targetId: existing.id, saveAlias: true }),
          });
          linkedCount++;
        } else {
          await apiRequest('/admin/subjects', {
            method: 'POST',
            body: JSON.stringify({ code, name, credits: 4, subjectType: bulkSubjTypes[key] ?? 'THEORY' }),
          });
          registeredCount++;
        }
      }

      for (const item of summary.missingClassrooms) {
        const key = `CLASSROOM:${item.rawValue}`;
        if (!bulkRegSelected[key]) continue;
        const roomCode = item.rawValue.trim().toUpperCase();
        const existing = classrooms.find((c) => c.roomCode.toUpperCase() === roomCode);
        if (existing) {
          await apiRequest(`/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/bulk-resolve`, {
            method: 'POST',
            body: JSON.stringify({ category: 'CLASSROOM', rawValue: item.rawValue, targetId: existing.id, saveAlias: true }),
          });
          linkedCount++;
        } else {
          await apiRequest('/admin/classrooms', {
            method: 'POST',
            body: JSON.stringify({
              roomCode,
              roomName: `Room ${item.rawValue}`,
              building: 'Main Block',
              roomType: roomCode.includes('LAB') ? 'LAB' : 'CLASSROOM',
              capacity: 60,
            }),
          });
          registeredCount++;
        }
      }

      for (const item of summary.missingPeriods) {
        const key = `PERIOD:${item.rawValue}`;
        if (!bulkRegSelected[key]) continue;
        const numMatch = item.rawValue.match(/\d+/);
        const pNum = numMatch ? Number(numMatch[0]) : 0;
        const existing = periods.find((p) => p.periodNumber === pNum);
        if (existing) {
          await apiRequest(`/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/bulk-resolve`, {
            method: 'POST',
            body: JSON.stringify({ category: 'PERIOD', rawValue: item.rawValue, targetId: existing.id, saveAlias: false }),
          });
          linkedCount++;
        } else if (pNum > 0 && item.startTimeHint && item.endTimeHint) {
          await apiRequest('/admin/periods', {
            method: 'POST',
            body: JSON.stringify({
              periodNumber: pNum,
              label: `Period ${pNum}`,
              startTime: item.startTimeHint.length === 5 ? `${item.startTimeHint}:00` : item.startTimeHint,
              endTime: item.endTimeHint.length === 5 ? `${item.endTimeHint}:00` : item.endTimeHint,
              periodType: 'TEACHING',
              displayOrder: pNum,
            }),
          });
          registeredCount++;
        }
      }

      const revalidated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/revalidate`,
        { method: 'POST' },
      );
      setJobDetail(revalidated);
      await loadOptions();
      setBulkRegOpen(false);
      setFeedback(`Bulk review completed: ${registeredCount} registered, ${linkedCount} existing linked, and entries revalidated.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Bulk registration failed.');
    } finally {
      setSubmitting(false);
    }
  };

  const linkExistingAndClose = async (category: 'SUBJECT' | 'CLASSROOM' | 'PERIOD', rawValue: string, targetId: string) => {
    if (!jobDetail) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/bulk-resolve`,
        {
          method: 'POST',
          body: JSON.stringify({
            category,
            rawValue,
            targetId,
            saveAlias: category !== 'PERIOD',
          }),
        },
      );
      setJobDetail(updated);
      setRegModal(null);
      setFeedback(`Linked existing ${category.toLowerCase()} for "${rawValue}" without creating duplicates.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to link existing record.');
    } finally {
      setSubmitting(false);
    }
  };

  const assignExistingTeacherAndRevalidate = async () => {
    if (!jobDetail || !regModal || !regExistingTeacherId) return;
    setSubmitting(true);
    setError(null);
    try {
      // 1. Register or link any selected unregistered subjects first
      const subjectIdsToAssign = await resolveSelectedSubjectsForFaculty();
      if (regSaveFacultyAlias && !isPlaceholderFacultyLabel(regModal.rawValue)) {
        await apiRequest('/admin/timetables/intelligent-import/aliases', {
          method: 'POST',
          body: JSON.stringify({
            aliasType: 'FACULTY',
            aliasText: regModal.rawValue,
            targetId: regExistingTeacherId,
          }),
        }).catch(() => undefined);
      }
      const targetSecId = jobDetail.job.sectionId || secId;
      if (targetSecId) {
        for (const subjectId of subjectIdsToAssign) {
          await apiRequest('/admin/faculty-assignments', {
            method: 'POST',
            body: JSON.stringify({
              teacherId: regExistingTeacherId,
              subjectId,
              sectionId: targetSecId,
            }),
          }).catch(() => undefined);
        }
      }
      const revalidated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/revalidate`,
        { method: 'POST' },
      );
      setJobDetail(revalidated);
      await loadOptions();
      setRegModal(null);
      setFeedback(`Linked existing faculty for "${regModal.rawValue}" and revalidated affected entries.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to link existing faculty.');
    } finally {
      setSubmitting(false);
    }
  };

  const submitRegistrationAndRevalidate = async (e: FormEvent) => {
    e.preventDefault();
    if (!jobDetail || !regModal || !regConfirmed) return;
    setSubmitting(true);
    setError(null);
    try {
      if (regModal.category === 'SUBJECT') {
        await apiRequest('/admin/subjects', {
          method: 'POST',
          body: JSON.stringify({
            code: regSubjCode.trim().toUpperCase(),
            name: regSubjName.trim(),
            credits: regSubjCredits,
            subjectType: regSubjType,
          }),
        });
      } else if (regModal.category === 'FACULTY') {
        const selectedDept = depts.find((d) => d.id === (jobDetail.job.departmentId || deptId));
        if (!selectedDept) {
          throw new Error('Select a department in Academic Context before registering faculty.');
        }
        // 1. Validate & register/link any selected unregistered subjects before creating teacher/assignments
        const subjectIdsToAssign = await resolveSelectedSubjectsForFaculty();
        // 2. Register faculty as PENDING_ACTIVATION
        const created = await apiRequest<{ teacherId: string; facultyId: string; devActivationToken: string }>(
          '/admin/teachers',
          {
            method: 'POST',
            body: JSON.stringify({
              facultyId: regFacultyId.trim().toUpperCase(),
              firstName: regFirstName.trim(),
              lastName: regLastName.trim(),
              email: regEmail.trim(),
              mobileNumber: regMobile.trim(),
              departmentCode: selectedDept.code,
              designation: regDesignation.trim(),
            }),
          },
        );
        setIssuedActivationInfo({ facultyId: created.facultyId, token: created.devActivationToken });
        if (regSaveFacultyAlias && !isPlaceholderFacultyLabel(regModal.rawValue)) {
          await apiRequest('/admin/timetables/intelligent-import/aliases', {
            method: 'POST',
            body: JSON.stringify({
              aliasType: 'FACULTY',
              aliasText: regModal.rawValue,
              targetId: created.teacherId,
            }),
          }).catch(() => undefined);
        }
        // 3. Create faculty-subject assignments for all selected subjects
        const targetSecId = jobDetail.job.sectionId || secId;
        if (targetSecId) {
          for (const subjectId of subjectIdsToAssign) {
            await apiRequest('/admin/faculty-assignments', {
              method: 'POST',
              body: JSON.stringify({
                teacherId: created.teacherId,
                subjectId,
                sectionId: targetSecId,
              }),
            }).catch(() => undefined);
          }
        }
      } else if (regModal.category === 'CLASSROOM') {
        await apiRequest('/admin/classrooms', {
          method: 'POST',
          body: JSON.stringify({
            roomCode: regRoomCode.trim().toUpperCase(),
            roomName: regRoomName.trim(),
            building: regBuilding.trim(),
            roomType: regRoomType,
            capacity: regCapacity,
          }),
        });
      } else if (regModal.category === 'PERIOD') {
        if (regStartTime >= regEndTime) {
          throw new Error('Period start time must be before end time.');
        }
        await apiRequest('/admin/periods', {
          method: 'POST',
          body: JSON.stringify({
            periodNumber: regPeriodNum,
            label: regPeriodLabel.trim(),
            startTime: `${regStartTime}:00`,
            endTime: `${regEndTime}:00`,
            periodType: 'TEACHING',
            displayOrder: regPeriodNum,
          }),
        });
      }

      const revalidated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/revalidate`,
        { method: 'POST' },
      );
      setJobDetail(revalidated);
      await loadOptions();
      setRegModal(null);
      setFeedback(`Registered ${regModal.category.toLowerCase()} and automatically revalidated affected timetable entries.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to register academic record.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleReprocess = async () => {
    if (!jobDetail) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const cropPayload =
        cropPreset === 'table-center'
          ? { cropX: 0.05, cropY: 0.12, cropWidth: 0.9, cropHeight: 0.72 }
          : cropPreset === 'upper-half'
            ? { cropX: 0.02, cropY: 0.05, cropWidth: 0.96, cropHeight: 0.55 }
            : {};
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/reprocess`,
        {
          method: 'POST',
          body: JSON.stringify({
            rotationDegrees,
            ...cropPayload,
          }),
        },
      );
      setJobDetail(updated);
      setFeedback('Reprocessing started with updated orientation and crop settings.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to reprocess document.');
    } finally {
      setSubmitting(false);
    }
  };

  const requestSaveJobEffectiveDates = () => {
    if (!jobDetail) return;
    if (!jobContextFrom || !jobContextTo) {
      setError('Both Effective From and Effective To dates are required (YYYY-MM-DD).');
      return;
    }
    if (jobContextTo < jobContextFrom) {
      setError(`Effective To (${jobContextTo}) must be on or after Effective From (${jobContextFrom}).`);
      return;
    }
    setError(null);
    setJobDateConfirmOpen(true);
  };

  const confirmSaveJobEffectiveDates = async () => {
    if (!jobDetail) return;
    if (!jobContextFrom || !jobContextTo) {
      setError('Both Effective From and Effective To dates are required (YYYY-MM-DD).');
      return;
    }
    if (jobContextTo < jobContextFrom) {
      setError(`Effective To (${jobContextTo}) must be on or after Effective From (${jobContextFrom}).`);
      return;
    }
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await apiRequest<ImportJobDetailDto>(
        `/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/context`,
        {
          method: 'PATCH',
          body: JSON.stringify({
            academicYearId: jobDetail.job.academicYearId,
            departmentId: jobDetail.job.departmentId,
            semesterId: jobDetail.job.semesterId,
            sectionId: jobDetail.job.sectionId,
            effectiveFrom: jobContextFrom,
            effectiveTo: jobContextTo,
          }),
        },
      );
      setJobDetail(updated);
      setJobDateConfirmOpen(false);
      setError(null);
      setFeedback(`Updated job effective dates to ${jobContextFrom} – ${jobContextTo} and revalidated without repeating OCR.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update job effective dates.');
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
      setError(null);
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
      setError(null);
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
      setError(null);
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
        body: JSON.stringify({
          batchId: preview.batchId,
          academicYearId: yearId,
          departmentId: deptId,
          semesterId: semId,
          sectionId: secId,
          effectiveFrom,
          effectiveTo,
        }),
      });
      setError(null);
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
              <span style={{ color: 'var(--text-secondary)' }}>
                Effective From{selectedUploadYear ? ` (${selectedUploadYear.startDate} min)` : ''}
              </span>
              <input
                type="date"
                value={effectiveFrom}
                min={selectedUploadYear?.startDate}
                max={selectedUploadYear?.endDate}
                onChange={(e) => {
                  setEffectiveFrom(e.target.value);
                  setError(null);
                }}
                className="w-full rounded-xl border px-3 py-2 text-sm"
                style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                required
              />
            </label>
            <label className="space-y-1">
              <span style={{ color: 'var(--text-secondary)' }}>
                Effective To{selectedUploadYear ? ` (${selectedUploadYear.endDate} max)` : ''}
              </span>
              <input
                type="date"
                value={effectiveTo}
                min={selectedUploadYear?.startDate}
                max={selectedUploadYear?.endDate}
                onChange={(e) => {
                  setEffectiveTo(e.target.value);
                  setError(null);
                }}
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
              capture={mode === 'intelligent' ? 'environment' : undefined}
              onChange={(e) => {
                const picked = e.target.files?.[0] ?? null;
                setFile(picked);
                setSelectedPages('');
                setError(null);
              }}
              className="mt-3 text-xs"
            />
            {file && (
              <p className="mt-2 text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                Selected: {file.name} ({Math.max(1, Math.round(file.size / 1024))} KB)
              </p>
            )}
          </div>

          {mode === 'intelligent' && file && file.name.toLowerCase().endsWith('.pdf') && (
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
                  {(jobDetail.job.jobStatus === 'UPLOADED' || jobDetail.job.jobStatus === 'PROCESSING') && (
                    <button
                      type="button"
                      onClick={() => void refreshActiveJob(jobDetail.job.id).catch((err) => setError(err instanceof Error ? err.message : 'Refresh failed.'))}
                      className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      <RefreshCw className="h-3.5 w-3.5" /> Refresh Status
                    </button>
                  )}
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
                      className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium min-h-[44px] sm:min-h-0"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                    >
                      <XCircle className="h-3.5 w-3.5" /> Cancel Job
                    </button>
                  )}
                  {jobDetail.job.jobStatus !== 'PUBLISHED' && (
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() =>
                        setDiscardTargetJob({
                          id: jobDetail.job.id,
                          filename: jobDetail.job.originalFilename,
                          status: jobDetail.job.jobStatus,
                        })
                      }
                      className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-semibold min-h-[44px] sm:min-h-0"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                    >
                      <Trash2 className="h-3.5 w-3.5" /> Discard Import
                    </button>
                  )}
                </div>
              </div>

              {jobDetail.job.jobStatus === 'REVIEW_REQUIRED' && jobDetail.entries.length === 0 && (
                <div className="rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}>
                  Processing finished, but <strong>0 structured timetable entries</strong> were extracted. Use Rotate / Crop &amp; Reprocess on the preview panel, or add slots manually.
                </div>
              )}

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

              <div
                className="rounded-xl border p-3 flex flex-wrap items-end gap-3 text-xs"
                style={{
                  borderColor: jobDatesOutOfRange ? 'var(--status-error)' : 'var(--border-subtle)',
                  backgroundColor: 'var(--bg-main)',
                }}
                data-testid="job-effective-dates"
              >
                <div className="space-y-0.5 min-w-[180px]">
                  <span className="font-semibold block" style={{ color: jobDatesOutOfRange ? 'var(--status-error)' : 'var(--text-primary)' }}>
                    Stored Job Effective Dates (ISO — separate from new upload form)
                  </span>
                  <span style={{ color: 'var(--text-secondary)' }}>
                    Stored on job: <code>{jobDetail.job.effectiveFrom ?? 'unset'}</code> to <code>{jobDetail.job.effectiveTo ?? 'unset'}</code>
                    {activeJobYear && (
                      <>
                        {' '}· Academic Year {activeJobYear.yearLabel}:{' '}
                        <code>{activeJobYear.startDate}</code>–<code>{activeJobYear.endDate}</code> (inclusive)
                      </>
                    )}
                  </span>
                </div>
                <label className="space-y-1">
                  <span style={{ color: 'var(--text-secondary)' }}>Effective From</span>
                  <input
                    type="date"
                    aria-label="Job Effective From"
                    value={jobContextFrom}
                    min={activeJobYear?.startDate}
                    max={activeJobYear?.endDate}
                    onChange={(e) => { setJobContextFrom(e.target.value); setJobDateConfirmOpen(false); }}
                    className="rounded-lg border px-2.5 py-1.5 text-xs"
                    style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                <label className="space-y-1">
                  <span style={{ color: 'var(--text-secondary)' }}>Effective To</span>
                  <input
                    type="date"
                    aria-label="Job Effective To"
                    value={jobContextTo}
                    min={activeJobYear?.startDate}
                    max={activeJobYear?.endDate}
                    onChange={(e) => { setJobContextTo(e.target.value); setJobDateConfirmOpen(false); }}
                    className="rounded-lg border px-2.5 py-1.5 text-xs"
                    style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                  />
                </label>
                {activeJobYear && jobDatesOutOfRange && (
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() => {
                      setJobContextFrom(activeJobYear.startDate);
                      setJobContextTo(activeJobYear.endDate);
                      setError(null);
                      setJobDateConfirmOpen(true);
                    }}
                    className="rounded-xl border px-3 py-1.5 text-xs font-semibold disabled:opacity-50"
                    style={{ borderColor: 'var(--brand-primary)', color: 'var(--brand-primary)' }}
                  >
                    Use Academic Year Dates
                  </button>
                )}
                <button
                  type="button"
                  disabled={submitting || !jobContextFrom || !jobContextTo}
                  onClick={requestSaveJobEffectiveDates}
                  className="rounded-xl px-3 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                  style={{ backgroundColor: 'var(--brand-primary)' }}
                >
                  Save Dates &amp; Revalidate
                </button>
                {jobDateConfirmOpen && (
                  <div
                    role="alertdialog"
                    aria-label="Confirm stored job effective dates update"
                    className="w-full rounded-xl border p-3 flex flex-wrap items-center justify-between gap-3"
                    style={{ borderColor: 'var(--brand-primary)', backgroundColor: 'var(--surface-card)' }}
                  >
                    <p className="text-xs" style={{ color: 'var(--text-primary)' }}>
                      Confirm updating stored job dates without re-uploading or repeating OCR:{' '}
                      <code>{jobDetail.job.effectiveFrom ?? 'unset'}</code>–<code>{jobDetail.job.effectiveTo ?? 'unset'}</code>
                      {' → '}
                      <code>{jobContextFrom}</code>–<code>{jobContextTo}</code>. All existing entry mappings will be preserved.
                    </p>
                    <div className="flex gap-2">
                      <button
                        type="button"
                        onClick={() => setJobDateConfirmOpen(false)}
                        className="rounded-lg border px-2.5 py-1 text-xs font-medium"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                      >
                        Cancel
                      </button>
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() => void confirmSaveJobEffectiveDates()}
                        className="rounded-lg px-3 py-1 text-xs font-semibold text-white disabled:opacity-50"
                        style={{ backgroundColor: 'var(--brand-primary)' }}
                      >
                        Confirm &amp; Update Dates
                      </button>
                    </div>
                  </div>
                )}
              </div>

              {jobDetail.resolutionSummary && (
                <div className="space-y-3 pt-2 border-t" style={{ borderColor: 'var(--border-subtle)' }}>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap gap-2 text-[11px] font-medium">
                      <span className="rounded-full px-2.5 py-0.5" style={{ backgroundColor: 'rgba(16,185,129,0.12)', color: 'var(--status-success)' }}>
                        Resolved: {jobDetail.resolutionSummary.resolvedCount}
                      </span>
                      <span className="rounded-full px-2.5 py-0.5" style={{ backgroundColor: 'rgba(245,158,11,0.12)', color: 'var(--status-warning)' }}>
                        Uncertain: {jobDetail.resolutionSummary.uncertainCount}
                      </span>
                      <span className="rounded-full px-2.5 py-0.5" style={{ backgroundColor: 'rgba(239,68,68,0.12)', color: 'var(--status-error)' }}>
                        Missing: {jobDetail.resolutionSummary.missingCount}
                      </span>
                      <span className="rounded-full px-2.5 py-0.5" style={{ backgroundColor: 'rgba(239,68,68,0.18)', color: 'var(--status-error)' }}>
                        Conflicts: {jobDetail.resolutionSummary.conflictCount}
                      </span>
                      <span className="rounded-full px-2.5 py-0.5" style={{ backgroundColor: 'var(--bg-main)', color: 'var(--text-secondary)' }}>
                        Breaks Ignored: {jobDetail.resolutionSummary.breakCount}
                      </span>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      {jobDetail.job.jobStatus !== 'PUBLISHED' && jobDetail.job.jobStatus !== 'CANCELLED' && (
                        <>
                          <button
                            type="button"
                            disabled={submitting || autoLoading}
                            onClick={() => void handleAutoResolvePreview(false)}
                            className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white shadow-sm disabled:opacity-50 min-h-[44px] sm:min-h-0"
                            style={{ backgroundColor: 'var(--brand-primary)' }}
                          >
                            <Sparkles className="h-3.5 w-3.5" />
                            {autoLoading ? 'Analyzing Document...' : 'Auto Resolve Timetable'}
                          </button>
                          <button
                            type="button"
                            disabled={submitting || autoLoading}
                            onClick={() => void handleAutoResolvePreview(true)}
                            className="inline-flex items-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold disabled:opacity-50 min-h-[44px] sm:min-h-0"
                            style={{ borderColor: 'var(--brand-primary)', color: 'var(--brand-primary)' }}
                          >
                            <RefreshCw className="h-3.5 w-3.5" />
                            Fresh Analysis
                          </button>
                        </>
                      )}
                      {(jobDetail.resolutionSummary.missingSubjects.length +
                        jobDetail.resolutionSummary.missingClassrooms.length +
                        jobDetail.resolutionSummary.missingPeriods.length) > 0 && (
                        <button
                          type="button"
                          disabled={submitting}
                          onClick={openBulkRegistration}
                          className="inline-flex items-center gap-1 rounded-xl px-3 py-1 text-xs font-semibold text-white disabled:opacity-50"
                          style={{ backgroundColor: 'var(--brand-primary)' }}
                        >
                          <Plus className="h-3 w-3" /> Bulk Register Missing
                        </button>
                      )}
                      <Link
                        to={`/admin/import?mode=faculty&importJobId=${jobDetail.job.id}`}
                        className="inline-flex items-center gap-1 rounded-xl border px-3 py-1 text-xs font-medium"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                      >
                        <FileUp className="h-3 w-3" /> Bulk Import Faculty (CSV/XLSX)
                      </Link>
                      {Object.values(bulkTargets).some(Boolean) && (
                        <button
                          type="button"
                          disabled={submitting}
                          onClick={() => void handleBulkResolveAll()}
                          className="inline-flex items-center gap-1 rounded-xl px-3 py-1 text-xs font-semibold text-white disabled:opacity-50"
                          style={{ backgroundColor: 'var(--status-success)' }}
                        >
                          Apply All Selected Links
                        </button>
                      )}
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() => void handleRevalidate()}
                        className="inline-flex items-center gap-1 rounded-xl border px-3 py-1 text-xs font-medium disabled:opacity-50"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                      >
                        <RefreshCw className="h-3 w-3" /> Revalidate Matches
                      </button>
                    </div>
                  </div>

                  {issuedActivationInfo && (
                    <div className="rounded-xl border p-3 text-xs" style={{ borderColor: 'var(--status-success)', color: 'var(--text-primary)' }}>
                      Faculty <strong>{issuedActivationInfo.facultyId}</strong> created in <code>PENDING_ACTIVATION</code>. One-time activation token (share securely):{' '}
                      <code className="px-1.5 py-0.5 rounded bg-black/10">{issuedActivationInfo.token}</code>
                    </div>
                  )}

                  {autoPreview && (
                    <div
                      className="rounded-2xl border p-4 space-y-4 shadow-sm"
                      style={{ borderColor: 'var(--brand-primary)', backgroundColor: 'var(--surface-card)' }}
                      data-testid="auto-resolve-preview"
                    >
                      <div className="flex flex-wrap items-start justify-between gap-3">
                        <div className="space-y-1">
                          <h3 className="text-sm font-bold flex items-center gap-1.5" style={{ color: 'var(--text-primary)' }}>
                            <Sparkles className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                            Auto Resolve Preview ({autoPreview.campusTimezone})
                          </h3>
                          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                            Source read: <strong>{autoPreview.sourceDocumentRead ? 'Yes' : 'No'}</strong> · Legend entries:{' '}
                            <strong>{autoPreview.legendEntryCount}</strong> · Header periods/breaks:{' '}
                            <strong>{autoPreview.headerPeriodCount}</strong> · Estimated ready:{' '}
                            <strong>{autoPreview.readyEntryCount}</strong> · Blockers:{' '}
                            <strong>{autoPreview.remainingBlockerCount}</strong>
                            {autoPreview.freshAnalysisUsed && (
                              <> · Mode: <strong>Fresh Document Analysis</strong></>
                            )}
                            {autoPreview.counsellors.length > 0 && (
                              <> · Counsellors: <strong>{autoPreview.counsellors.join(', ')}</strong></>
                            )}
                          </p>
                          {(autoPreview.structuralCorruptionDetected || (autoPreview.staleAdminEntriesToReplace ?? 0) > 0) && (
                            <p className="text-[11px] font-medium" style={{ color: 'var(--status-warning)' }}>
                              Detected shifted/conflicting legacy mappings: <strong>{autoPreview.staleAdminEntriesToReplace ?? 0}</strong> stale admin-flagged entry(s) eligible for replacement,{' '}
                              <strong>{autoPreview.validAdminEntriesPreserved ?? 0}</strong> valid admin override(s) preserved.
                            </p>
                          )}
                        </div>
                        <button
                          type="button"
                          onClick={() => setAutoPreview(null)}
                          className="text-xs underline"
                          style={{ color: 'var(--text-secondary)' }}
                        >
                          Dismiss Preview
                        </button>
                      </div>

                      <div className="grid grid-cols-1 lg:grid-cols-2 gap-3 text-xs">
                        {(autoPreview.faculty ?? []).length > 0 && (
                          <div className="lg:col-span-2 rounded-xl border p-3 space-y-1.5" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <h4 className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                                Faculty — Existing vs Missing ({autoPreview.existingFacultyCount ?? 0} Registered · {autoPreview.missingFacultyCount ?? 0} Missing · {autoPreview.ambiguousFacultyCount ?? 0} Ambiguous)
                              </h4>
                              {(autoPreview.missingFacultyCount ?? 0) > 0 && (
                                <Link
                                  to={`/admin/import?mode=faculty&importJobId=${jobDetail.job.id}`}
                                  className="text-[11px] font-semibold underline"
                                  style={{ color: 'var(--brand-primary)' }}
                                >
                                  Open Prefilled Missing Faculty Bulk Import
                                </Link>
                              )}
                            </div>
                            <ul className="grid grid-cols-1 md:grid-cols-2 gap-x-4 gap-y-1 max-h-48 overflow-y-auto">
                              {autoPreview.faculty!.map((f) => (
                                <li key={`${f.status}-${f.rawName}`} className="flex flex-wrap items-center justify-between gap-1">
                                  <span style={{ color: 'var(--text-primary)' }}>
                                    <strong>{f.matchedFacultyId ? `${f.matchedFacultyId} (${f.matchedFullName})` : f.rawName}</strong>
                                    {f.subjectCodes.length > 0 ? ` · ${f.subjectCodes.join(', ')}` : ''}
                                    {f.jointFaculty ? ' · Joint' : ''}
                                  </span>
                                  <span
                                    className="rounded px-1.5 py-0.5 text-[10px] font-semibold"
                                    style={{
                                      border: '1px solid var(--border-subtle)',
                                      color:
                                        f.status === 'REGISTERED'
                                          ? 'var(--status-success)'
                                          : f.status === 'AMBIGUOUS'
                                            ? 'var(--status-warning)'
                                            : 'var(--status-error)',
                                    }}
                                  >
                                    {f.status} · {f.matchType}
                                  </span>
                                </li>
                              ))}
                            </ul>
                          </div>
                        )}

                        <div className="rounded-xl border p-3 space-y-1.5" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                          <h4 className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                            Subjects ({autoPreview.subjects.length})
                          </h4>
                          {autoPreview.subjects.length === 0 ? (
                            <p style={{ color: 'var(--text-secondary)' }}>All referenced subjects are up to date.</p>
                          ) : (
                            <ul className="space-y-1 max-h-44 overflow-y-auto">
                              {autoPreview.subjects.map((s) => (
                                <li key={`${s.action}-${s.subjectCode}`} className="flex flex-wrap items-center justify-between gap-1">
                                  <span style={{ color: 'var(--text-primary)' }}>
                                    <strong>{s.subjectCode}</strong> — {s.subjectName}
                                    {s.previousName ? ` (was "${s.previousName}")` : ''}
                                  </span>
                                  <span className="rounded px-1.5 py-0.5 text-[10px] font-semibold" style={{ border: '1px solid var(--border-subtle)', color: s.source === 'ACTIVITY_TEMPLATE' ? 'var(--status-warning)' : 'var(--brand-primary)' }}>
                                    {s.action} · {s.subjectType} · {s.credits}cr
                                  </span>
                                </li>
                              ))}
                            </ul>
                          )}
                        </div>

                        <div className="rounded-xl border p-3 space-y-1.5" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                          <h4 className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                            Periods &amp; Breaks ({autoPreview.periods.length})
                          </h4>
                          {autoPreview.periods.length === 0 ? (
                            <p style={{ color: 'var(--text-secondary)' }}>No period changes extracted.</p>
                          ) : (
                            <ul className="space-y-1 max-h-44 overflow-y-auto">
                              {autoPreview.periods.map((p) => (
                                <li key={`${p.periodNumber}-${p.label}`} className="flex flex-wrap items-center justify-between gap-1">
                                  <span style={{ color: 'var(--text-primary)' }}>
                                    <strong>{p.label}</strong> ({p.periodType}): {p.proposedStartTime.slice(0, 5)}–{p.proposedEndTime.slice(0, 5)}
                                    {p.currentStartTime && p.action === 'UPDATE_TIMING'
                                      ? ` (was ${p.currentStartTime.slice(0, 5)}–${p.currentEndTime?.slice(0, 5)})`
                                      : ''}
                                    {p.dependentTimetableEntries > 0 && (
                                      <span style={{ color: 'var(--status-warning)' }}> · impacts {p.dependentTimetableEntries} entry(s)</span>
                                    )}
                                  </span>
                                  <span className="rounded px-1.5 py-0.5 text-[10px] font-semibold" style={{ border: '1px solid var(--border-subtle)', color: p.action === 'UPDATE_TIMING' ? 'var(--status-warning)' : 'var(--status-success)' }}>
                                    {p.action}
                                  </span>
                                </li>
                              ))}
                            </ul>
                          )}
                        </div>

                        <div className="rounded-xl border p-3 space-y-1.5" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                          <h4 className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                            Faculty &amp; Joint Assignments ({autoPreview.assignments.length})
                          </h4>
                          <ul className="space-y-1 max-h-48 overflow-y-auto">
                            {autoPreview.assignments.map((a, idx) => (
                              <li key={`${a.subjectCode}-${a.sourceToken}-${idx}`} className="flex flex-wrap items-center justify-between gap-1">
                                <span style={{ color: 'var(--text-primary)' }}>
                                  <strong>{a.subjectCode}</strong> ·{' '}
                                  {a.facultyId ? `${a.facultyId} (${a.teacherName})` : a.sourceToken}
                                  {a.jointFaculty ? ' · Joint' : ''}
                                </span>
                                <span
                                  className="rounded px-1.5 py-0.5 text-[10px] font-semibold"
                                  style={{
                                    border: '1px solid var(--border-subtle)',
                                    color:
                                      a.action === 'UNRESOLVED'
                                        ? 'var(--status-error)'
                                        : a.needsConfirmation
                                          ? 'var(--status-warning)'
                                          : 'var(--status-success)',
                                  }}
                                >
                                  {a.action} · {a.matchType}
                                </span>
                              </li>
                            ))}
                          </ul>
                        </div>

                        <div className="rounded-xl border p-3 space-y-1.5" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                          <h4 className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                            Classrooms ({autoPreview.classrooms.length}) &amp; Activities ({autoPreview.activities.length})
                          </h4>
                          <ul className="space-y-1 max-h-48 overflow-y-auto">
                            {autoPreview.classrooms.map((c) => (
                              <li key={c.roomCode} className="flex items-center justify-between gap-1">
                                <span style={{ color: 'var(--text-primary)' }}>
                                  Room <strong>{c.roomCode}</strong> ({c.roomType})
                                </span>
                                <span className="text-[10px] font-semibold" style={{ color: 'var(--status-success)' }}>{c.action}</span>
                              </li>
                            ))}
                            {autoPreview.activities.map((act) => (
                              <li key={`${act.classType}-${act.rawLabel}`} className="flex flex-wrap items-center justify-between gap-1">
                                <span style={{ color: 'var(--text-primary)' }}>
                                  <strong>{act.rawLabel}</strong> ({act.classType.replaceAll('_', ' ')}) · {act.occurrenceCount} slot(s)
                                </span>
                                <span className="text-[10px] font-semibold" style={{ color: act.hasLegendFaculty ? 'var(--status-success)' : act.allowWithoutFaculty ? 'var(--status-warning)' : 'var(--status-error)' }}>
                                  {act.hasLegendFaculty
                                    ? `Faculty: ${act.matchedFacultyLabels.join(' + ')}`
                                    : act.allowWithoutFaculty
                                      ? 'Policy: may omit faculty'
                                      : 'Requires faculty'}
                                </span>
                              </li>
                            ))}
                          </ul>
                        </div>
                      </div>

                      {(autoPreview.replacedEntryDiffs ?? []).length > 0 && (
                        <div className="rounded-xl border p-3 space-y-2 text-xs" style={{ borderColor: 'var(--status-warning)', backgroundColor: 'var(--bg-main)' }}>
                          <div className="flex items-center justify-between gap-2">
                            <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                              Before → After Mapping Diff ({autoPreview.replacedEntryDiffs!.length})
                            </span>
                            <button
                              type="button"
                              onClick={() => setAutoShowDiffs((v) => !v)}
                              className="underline text-[11px]"
                              style={{ color: 'var(--brand-primary)' }}
                            >
                              {autoShowDiffs ? 'Hide Diff' : 'Show Diff'}
                            </button>
                          </div>
                          {autoShowDiffs && (
                            <div className="max-h-52 overflow-y-auto overflow-x-auto">
                              <table className="w-full text-[11px] text-left">
                                <thead>
                                  <tr style={{ color: 'var(--text-secondary)' }}>
                                    <th className="py-1 pr-2">Action</th>
                                    <th className="py-1 pr-2">Day</th>
                                    <th className="py-1 pr-2">Old Slot</th>
                                    <th className="py-1 pr-2">New Slot</th>
                                    <th className="py-1">Reason</th>
                                  </tr>
                                </thead>
                                <tbody>
                                  {autoPreview.replacedEntryDiffs!.map((d, idx) => (
                                    <tr key={d.entryId ?? idx} className="border-t" style={{ borderColor: 'var(--border-subtle)' }}>
                                      <td className="py-1 pr-2 font-semibold" style={{ color: d.action === 'PRESERVE_VALID' ? 'var(--status-success)' : 'var(--status-warning)' }}>
                                        {d.action}{d.wasResolvedByAdmin ? ' (admin)' : ''}
                                      </td>
                                      <td className="py-1 pr-2">{d.dayOfWeek}</td>
                                      <td className="py-1 pr-2">
                                        {d.oldPeriod} {d.oldTime} · {d.oldSubject}
                                      </td>
                                      <td className="py-1 pr-2">
                                        {d.newPeriod ? `${d.newPeriod} ${d.newTime ?? ''} · ${d.newSubject ?? ''}` : '—'}
                                      </td>
                                      <td className="py-1">{d.reason}</td>
                                    </tr>
                                  ))}
                                </tbody>
                              </table>
                            </div>
                          )}
                        </div>
                      )}

                      {autoPreview.entryCorrections.length > 0 && (
                        <div className="rounded-xl border p-3 space-y-2 text-xs" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                          <div className="flex items-center justify-between gap-2">
                            <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                              Planned Entry Corrections ({autoPreview.entryCorrections.length})
                            </span>
                            <button
                              type="button"
                              onClick={() => setAutoShowEntries((v) => !v)}
                              className="underline text-[11px]"
                              style={{ color: 'var(--brand-primary)' }}
                            >
                              {autoShowEntries ? 'Hide Details' : 'Show Details'}
                            </button>
                          </div>
                          {autoShowEntries && (
                            <div className="max-h-48 overflow-y-auto overflow-x-auto">
                              <table className="w-full text-[11px] text-left">
                                <thead>
                                  <tr style={{ color: 'var(--text-secondary)' }}>
                                    <th className="py-1 pr-2">Day</th>
                                    <th className="py-1 pr-2">Period</th>
                                    <th className="py-1 pr-2">Time</th>
                                    <th className="py-1 pr-2">Subject</th>
                                    <th className="py-1 pr-2">Faculty</th>
                                    <th className="py-1">Type / Span</th>
                                  </tr>
                                </thead>
                                <tbody>
                                  {autoPreview.entryCorrections.map((ec, idx) => (
                                    <tr key={ec.entryId ?? idx} className="border-t" style={{ borderColor: 'var(--border-subtle)' }}>
                                      <td className="py-1 pr-2">{ec.dayOfWeek}</td>
                                      <td className="py-1 pr-2">{ec.newPeriodLabel ?? ec.rawPeriodText}</td>
                                      <td className="py-1 pr-2">{ec.newStartTime?.slice(0, 5)}–{ec.newEndTime?.slice(0, 5)}</td>
                                      <td className="py-1 pr-2">{ec.resolvedSubjectCode ?? ec.rawSubjectText}</td>
                                      <td className="py-1 pr-2">{ec.resolvedFacultyLabels.join(' + ') || '—'}</td>
                                      <td className="py-1">{ec.classType} ×{ec.spanPeriods}</td>
                                    </tr>
                                  ))}
                                </tbody>
                              </table>
                            </div>
                          )}
                        </div>
                      )}

                      {autoPreview.blockers.length > 0 && (
                        <div className="rounded-xl border p-3 space-y-1 text-xs" style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)' }}>
                          <p className="font-semibold">Genuine Blockers Requiring Attention ({autoPreview.blockers.length})</p>
                          <ul className="list-disc pl-5 space-y-0.5">
                            {autoPreview.blockers.map((b, i) => (
                              <li key={`${b.category}-${b.label}-${i}`}>
                                <strong>[{b.category}] {b.label}</strong>: {b.reason}
                              </li>
                            ))}
                          </ul>
                        </div>
                      )}

                      <div className="flex flex-col gap-1.5 text-xs" style={{ color: 'var(--text-primary)' }}>
                        {(autoPreview.staleAdminEntriesToReplace ?? 0) > 0 && (
                          <label className="inline-flex items-center gap-2 cursor-pointer font-medium" style={{ color: 'var(--status-warning)' }}>
                            <input
                              type="checkbox"
                              checked={autoReplaceStaleAdmin}
                              onChange={(e) => setAutoReplaceStaleAdmin(e.target.checked)}
                            />
                            <span>
                              Replace {autoPreview.staleAdminEntriesToReplace} stale/conflicting admin-flagged entry(s) shown in Before → After diff (preserves {autoPreview.validAdminEntriesPreserved ?? 0} valid admin override(s))
                            </span>
                          </label>
                        )}
                        {autoPreview.periods.some((p) => p.action === 'UPDATE_TIMING') && (
                          <label className="inline-flex items-center gap-2 cursor-pointer">
                            <input
                              type="checkbox"
                              checked={autoConfirmPeriodUpdates}
                              onChange={(e) => setAutoConfirmPeriodUpdates(e.target.checked)}
                            />
                            <span>Update mismatched period timings from document header ({autoPreview.campusTimezone})</span>
                          </label>
                        )}
                        {autoPreview.subjects.some((s) => s.source === 'ACTIVITY_TEMPLATE') && (
                          <label className="inline-flex items-center gap-2 cursor-pointer">
                            <input
                              type="checkbox"
                              checked={autoConfirmActivitySubjects}
                              onChange={(e) => setAutoConfirmActivitySubjects(e.target.checked)}
                            />
                            <span>Create 0-credit ELECTIVE template subjects for non-teaching activities without legend codes</span>
                          </label>
                        )}
                        {autoPreview.activities.some((a) => a.allowWithoutFaculty && !a.hasLegendFaculty) && (
                          <label className="inline-flex items-center gap-2 cursor-pointer">
                            <input
                              type="checkbox"
                              checked={autoConfirmNoFacultyActivities}
                              onChange={(e) => setAutoConfirmNoFacultyActivities(e.target.checked)}
                            />
                            <span>Confirm policy-permitted activities without faculty (creates zero fake teachers or aliases)</span>
                          </label>
                        )}
                        {autoPreview.assignments.some((a) => a.matchType === 'UNIQUE_INITIAL_ORDER') && (
                          <label className="inline-flex items-center gap-2 cursor-pointer">
                            <input
                              type="checkbox"
                              checked={autoConfirmInitialOrder}
                              onChange={(e) => setAutoConfirmInitialOrder(e.target.checked)}
                            />
                            <span>Confirm unique initial-order faculty matches (e.g. MSC → M S Chethan, RS → R Suthan)</span>
                          </label>
                        )}
                      </div>

                      <div className="flex flex-wrap items-center justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => setAutoPreview(null)}
                          className="rounded-xl border px-3 py-2 text-xs font-medium min-h-[44px] sm:min-h-0"
                          style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                        >
                          Cancel
                        </button>
                        <button
                          type="button"
                          disabled={submitting}
                          onClick={() => void handleAutoResolveApply()}
                          className="inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white shadow-sm disabled:opacity-50 min-h-[44px] sm:min-h-0"
                          style={{ backgroundColor: 'var(--status-success)' }}
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" />
                          {submitting ? 'Applying...' : 'Confirm & Apply All'}
                        </button>
                      </div>
                    </div>
                  )}

                  {autoResult && autoResult.remainingBlockers.length > 0 && (
                    <div className="rounded-xl border p-3 text-xs space-y-1" style={{ borderColor: 'var(--status-warning)', color: 'var(--status-warning)' }}>
                      <p className="font-semibold">Remaining Blockers After Auto Resolve ({autoResult.remainingBlockers.length})</p>
                      <ul className="list-disc pl-5">
                        {autoResult.remainingBlockers.map((b, i) => (
                          <li key={i}>
                            <strong>[{b.category}] {b.label}</strong>: {b.reason}
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}

                  {(jobDetail.resolutionSummary.subjectTimingIssues ?? []).length > 0 && (
                    <div className="rounded-xl border p-3 space-y-2" style={{ borderColor: 'var(--status-error)' }}>
                      <h4 className="text-xs font-semibold" style={{ color: 'var(--status-error)' }}>
                        Subject Names Containing Period Timings ({jobDetail.resolutionSummary.subjectTimingIssues!.length})
                      </h4>
                      <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                        Replace each period timing with the verified subject name before publishing.
                      </p>
                      <div className="space-y-1.5">
                        {jobDetail.resolutionSummary.subjectTimingIssues!.map((issue) => (
                          <div
                            key={issue.subjectId}
                            className="flex flex-wrap items-center justify-between gap-2 text-xs rounded-lg p-2"
                            style={{ backgroundColor: 'var(--bg-main)' }}
                          >
                            <span style={{ color: 'var(--text-primary)' }}>
                              <strong>{issue.subjectCode}</strong> — current name: <code style={{ color: 'var(--status-error)' }}>{issue.currentName}</code>
                            </span>
                            <div className="flex flex-wrap items-center gap-1.5">
                              <input
                                type="text"
                                aria-label={`Verified subject name for ${issue.subjectCode}`}
                                placeholder="Enter verified subject name"
                                value={subjectNameFixes[issue.subjectId] ?? ''}
                                onChange={(e) => setSubjectNameFixes((p) => ({ ...p, [issue.subjectId]: e.target.value }))}
                                className="rounded-lg border px-2 py-1 text-[11px] min-w-[200px]"
                                style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                              />
                              <button
                                type="button"
                                disabled={submitting}
                                onClick={() => void handleFixSubjectName(issue)}
                                className="rounded-lg px-2.5 py-1 text-[11px] font-semibold text-white"
                                style={{ backgroundColor: 'var(--brand-primary)' }}
                              >
                                Save Subject Name
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {(jobDetail.resolutionSummary.missingAssignments ?? []).length > 0 && (
                    <div className="rounded-xl border p-3 space-y-2" style={{ borderColor: 'var(--brand-primary)' }}>
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <h4 className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                          Missing Faculty–Subject Assignments ({jobDetail.resolutionSummary.missingAssignments!.length})
                        </h4>
                        {jobDetail.resolutionSummary.missingAssignments!.some((m) => m.readyToCreate && m.matchedTeacherId) && (
                          <button
                            type="button"
                            disabled={submitting}
                            onClick={() => {
                              const batch = jobDetail.resolutionSummary!.missingAssignments!
                                .filter((m) => m.readyToCreate && m.matchedTeacherId)
                                .map((m) => ({
                                  teacherId: m.matchedTeacherId!,
                                  subjectId: m.subjectId,
                                  facultyToken: m.facultyToken,
                                  saveAlias: assignSaveAlias[`${m.facultyToken}::${m.subjectId}`] ?? true,
                                }));
                              void handleCreateAssignments(batch);
                            }}
                            className="rounded-lg px-3 py-1 text-[11px] font-semibold text-white disabled:opacity-50"
                            style={{ backgroundColor: 'var(--status-success)' }}
                          >
                            Bulk Create All Matched Assignments
                          </button>
                        )}
                      </div>
                      <div className="space-y-1.5">
                        {jobDetail.resolutionSummary.missingAssignments!.map((m) => {
                          const key = `${m.facultyToken}::${m.subjectId}`;
                          const pickedTeacherId = assignTeacherPick[key] ?? m.matchedTeacherId ?? '';
                          const saveAlias = assignSaveAlias[key] ?? true;
                          return (
                            <div
                              key={key}
                              className="flex flex-wrap items-center justify-between gap-2 text-xs rounded-lg p-2"
                              style={{ backgroundColor: 'var(--bg-main)' }}
                            >
                              <div>
                                <strong style={{ color: 'var(--text-primary)' }}>
                                  {m.subjectCode} · {m.facultyToken}
                                </strong>{' '}
                                <span style={{ color: 'var(--text-secondary)' }}>
                                  ({m.occurrenceCount} slot{m.occurrenceCount > 1 ? 's' : ''}) ·{' '}
                                  {m.matchedFacultyId
                                    ? `Matched ${m.matchedFacultyId} (${m.matchedTeacherName}) [${m.matchType}]`
                                    : m.candidates.length > 0
                                      ? `${m.candidates.length} possible existing match(es)`
                                      : 'Select existing faculty or register inline'}
                                </span>
                              </div>
                              <div className="flex flex-wrap items-center gap-1.5">
                                <select
                                  aria-label={`Select existing faculty for ${m.subjectCode} ${m.facultyToken}`}
                                  value={pickedTeacherId}
                                  onChange={(e) => setAssignTeacherPick((p) => ({ ...p, [key]: e.target.value }))}
                                  className="rounded-lg border px-2 py-1 text-[11px]"
                                  style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                >
                                  <option value="">Select existing faculty...</option>
                                  {m.candidates.length > 0 && (
                                    <optgroup label="Matched Candidates">
                                      {m.candidates.map((c) => (
                                        <option key={c.teacherId} value={c.teacherId}>
                                          {c.facultyId} — {c.fullName} ({c.matchType})
                                        </option>
                                      ))}
                                    </optgroup>
                                  )}
                                  <optgroup label="All Registered Faculty">
                                    {teachers.map((t) => (
                                      <option key={t.id} value={t.id}>
                                        {t.facultyId} — {`${t.firstName} ${t.lastName}`.trim()}
                                      </option>
                                    ))}
                                  </optgroup>
                                </select>
                                <label className="inline-flex items-center gap-1 text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                                  <input
                                    type="checkbox"
                                    checked={saveAlias}
                                    onChange={(e) => setAssignSaveAlias((p) => ({ ...p, [key]: e.target.checked }))}
                                  />
                                  Alias
                                </label>
                                <button
                                  type="button"
                                  disabled={submitting || !pickedTeacherId}
                                  onClick={() =>
                                    void handleCreateAssignments([
                                      {
                                        teacherId: pickedTeacherId,
                                        subjectId: m.subjectId,
                                        facultyToken: m.facultyToken,
                                        saveAlias,
                                      },
                                    ])
                                  }
                                  className="rounded-lg px-2.5 py-1 text-[11px] font-semibold text-white disabled:opacity-40"
                                  style={{ backgroundColor: 'var(--brand-primary)' }}
                                >
                                  Create Assignment
                                </button>
                              </div>
                            </div>
                          );
                        })}
                      </div>
                    </div>
                  )}

                  {(jobDetail.resolutionSummary.activitiesWithoutFaculty ?? []).length > 0 && (
                    <div className="rounded-xl border p-3 space-y-2" style={{ borderColor: 'var(--status-warning)' }}>
                      <div className="space-y-0.5">
                        <h4 className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                          Activities &amp; Slots Without Faculty ({jobDetail.resolutionSummary.activitiesWithoutFaculty!.length})
                        </h4>
                        <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                          Assign an existing faculty member or confirm activities without faculty where permitted by policy. No dummy faculty accounts or aliases are created.
                        </p>
                      </div>
                      <div className="space-y-1.5">
                        {jobDetail.resolutionSummary.activitiesWithoutFaculty!.map((act) => {
                          const key = `${act.classType}::${act.subjectLabel}`;
                          return (
                            <div
                              key={key}
                              className="flex flex-wrap items-center justify-between gap-2 text-xs rounded-lg p-2"
                              style={{ backgroundColor: 'var(--bg-main)' }}
                            >
                              <div>
                                <strong style={{ color: 'var(--text-primary)' }}>{act.subjectLabel}</strong>{' '}
                                <span
                                  className="rounded px-1.5 py-0.5 text-[10px] font-semibold"
                                  style={{ border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}
                                >
                                  {act.classType.replaceAll('_', ' ')}
                                </span>{' '}
                                <span style={{ color: 'var(--text-secondary)' }}>
                                  ({act.occurrenceCount} slot{act.occurrenceCount > 1 ? 's' : ''}) ·{' '}
                                  {act.allowWithoutFaculty
                                    ? 'May omit faculty with confirmation'
                                    : 'Faculty required by policy'}
                                </span>
                              </div>
                              <div className="flex flex-wrap items-center gap-1.5">
                                {act.subjectId ? (
                                  <select
                                    aria-label={`Assign existing faculty for ${act.subjectLabel}`}
                                    value={activityTeacherPick[key] ?? ''}
                                    onChange={(e) => setActivityTeacherPick((p) => ({ ...p, [key]: e.target.value }))}
                                    className="rounded-lg border px-2 py-1 text-[11px]"
                                    style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                  >
                                    <option value="">Assign existing faculty...</option>
                                    {teachers.map((t) => (
                                      <option key={t.id} value={t.id}>
                                        {t.facultyId} — {`${t.firstName} ${t.lastName}`.trim()}
                                      </option>
                                    ))}
                                  </select>
                                ) : (
                                  <select
                                    aria-label={`Assign existing faculty assignment for ${act.subjectLabel}`}
                                    value={activityAssignPick[key] ?? ''}
                                    onChange={(e) => setActivityAssignPick((p) => ({ ...p, [key]: e.target.value }))}
                                    className="rounded-lg border px-2 py-1 text-[11px]"
                                    style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                  >
                                    <option value="">Assign existing faculty...</option>
                                    {assignments.map((a) => (
                                      <option key={a.id} value={a.id}>
                                        {a.facultyId} — {a.teacherName} ({a.subjectCode})
                                      </option>
                                    ))}
                                  </select>
                                )}
                                <button
                                  type="button"
                                  disabled={submitting || !(act.subjectId ? activityTeacherPick[key] : activityAssignPick[key])}
                                  onClick={() => void handleAssignActivityFaculty(act)}
                                  className="rounded-lg border px-2.5 py-1 text-[11px] font-medium disabled:opacity-40"
                                  style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                                >
                                  Assign Faculty
                                </button>
                                <button
                                  type="button"
                                  disabled={submitting || !act.allowWithoutFaculty}
                                  title={
                                    act.allowWithoutFaculty
                                      ? 'Confirm this activity without assigning a faculty member'
                                      : 'Institutional policy requires an assigned faculty member'
                                  }
                                  onClick={() => void handleConfirmActivityWithoutFaculty(act)}
                                  className="rounded-lg px-2.5 py-1 text-[11px] font-semibold text-white disabled:opacity-40"
                                  style={{ backgroundColor: act.allowWithoutFaculty ? 'var(--status-success)' : 'var(--text-secondary)' }}
                                >
                                  Confirm Without Faculty
                                </button>
                              </div>
                            </div>
                          );
                        })}
                      </div>
                    </div>
                  )}

                  {[
                    { title: 'Missing Subjects', items: jobDetail.resolutionSummary.missingSubjects },
                    {
                      title: 'Missing Faculty / Assignments',
                      items: jobDetail.resolutionSummary.missingFaculty.filter(
                        (f) => !isPlaceholderFacultyLabel(f.rawValue),
                      ),
                    },
                    { title: 'Missing Classrooms', items: jobDetail.resolutionSummary.missingClassrooms },
                    { title: 'Missing Periods', items: jobDetail.resolutionSummary.missingPeriods },
                  ]
                    .filter((g) => g.items.length > 0)
                    .map((group) => (
                      <div key={group.title} className="rounded-xl border p-3 space-y-2" style={{ borderColor: 'var(--border-subtle)' }}>
                        <h4 className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                          {group.title} ({group.items.length} unique)
                        </h4>
                        <div className="space-y-1.5">
                          {group.items.map((item) => {
                            const key = `${item.category}:${item.rawValue}`;
                            return (
                              <div key={key} className="flex flex-wrap items-center justify-between gap-2 text-xs rounded-lg p-2" style={{ backgroundColor: 'var(--bg-main)' }}>
                                <div>
                                  <strong style={{ color: 'var(--text-primary)' }}>{item.rawValue}</strong>{' '}
                                  <span style={{ color: 'var(--text-secondary)' }}>
                                    ({item.occurrenceCount} slot{item.occurrenceCount > 1 ? 's' : ''})
                                    {item.secondaryHint ? ` · ${item.secondaryHint}` : ''}
                                  </span>
                                </div>
                                <div className="flex flex-wrap items-center gap-1.5">
                                  <select
                                    aria-label={`Link existing ${item.category} for ${item.rawValue}`}
                                    value={bulkTargets[key] ?? ''}
                                    onChange={(e) => setBulkTargets((prev) => ({ ...prev, [key]: e.target.value }))}
                                    className="rounded-lg border px-2 py-1 text-[11px]"
                                    style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                  >
                                    <option value="">Link existing...</option>
                                    {item.category === 'SUBJECT' && subjects.map((s) => (
                                      <option key={s.id} value={s.id}>{s.code} — {s.name}</option>
                                    ))}
                                    {item.category === 'FACULTY' && assignments.map((a) => (
                                      <option key={a.id} value={a.id}>{a.facultyId} — {a.teacherName} ({a.subjectCode})</option>
                                    ))}
                                    {item.category === 'CLASSROOM' && classrooms.map((c) => (
                                      <option key={c.id} value={c.id}>{c.roomCode} — {c.roomName}</option>
                                    ))}
                                    {item.category === 'PERIOD' && periods.map((p) => (
                                      <option key={p.id} value={p.id}>P{p.periodNumber} ({p.startTime}–{p.endTime})</option>
                                    ))}
                                  </select>
                                  {item.category !== 'PERIOD' && (
                                    <label className="inline-flex items-center gap-1 text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                                      <input
                                        type="checkbox"
                                        checked={Boolean(bulkAliases[key])}
                                        onChange={(e) => setBulkAliases((prev) => ({ ...prev, [key]: e.target.checked }))}
                                      />
                                      Alias
                                    </label>
                                  )}
                                  <button
                                    type="button"
                                    disabled={submitting}
                                    onClick={() => void handleBulkLink(item)}
                                    className="rounded-lg border px-2 py-1 text-[11px] font-medium"
                                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                                  >
                                    Bulk Link
                                  </button>
                                  <button
                                    type="button"
                                    disabled={submitting}
                                    onClick={() => openRegModal(item)}
                                    className="rounded-lg px-2 py-1 text-[11px] font-semibold text-white"
                                    style={{ backgroundColor: 'var(--brand-primary)' }}
                                  >
                                    {item.category === 'FACULTY' ? 'Register Faculty' : 'Register'}
                                  </button>
                                </div>
                              </div>
                            );
                          })}
                        </div>
                      </div>
                    ))}
                  {(jobDetail.resolutionSummary.periodTimingMismatches ?? []).length > 0 && (
                    <div className="rounded-xl border p-3 space-y-2" style={{ borderColor: 'var(--status-warning)' }}>
                      <h4 className="text-xs font-semibold" style={{ color: 'var(--status-warning)' }}>
                        Period Timing Mismatches ({jobDetail.resolutionSummary.periodTimingMismatches!.length})
                      </h4>
                      <div className="space-y-1.5">
                        {jobDetail.resolutionSummary.periodTimingMismatches!.map((m) => {
                          const multiBlock = isMultiPeriodMismatch(m);
                          return (
                          <div
                            key={`${m.periodId}-${m.extractedStartTime}-${m.extractedEndTime}`}
                            className="flex flex-wrap items-center justify-between gap-2 text-xs rounded-lg p-2"
                            style={{ backgroundColor: 'var(--bg-main)' }}
                          >
                            <span style={{ color: 'var(--text-primary)' }}>
                              <strong>{m.periodLabel}</strong>: DB {m.configuredStartTime.slice(0, 5)}–{m.configuredEndTime.slice(0, 5)} vs Document{' '}
                              {m.extractedStartTime.slice(0, 5)}–{m.extractedEndTime.slice(0, 5)} ({m.occurrenceCount} slot{m.occurrenceCount > 1 ? 's' : ''})
                              {multiBlock && (
                                <span className="ml-1.5" style={{ color: 'var(--status-warning)' }}>
                                  — Multi-period block: configure subsequent period(s) instead of extending {m.periodLabel}
                                </span>
                              )}
                            </span>
                            <div className="flex flex-wrap gap-1.5">
                              {!multiBlock && (
                                <button
                                  type="button"
                                  disabled={submitting}
                                  onClick={() => void handleResolvePeriodMismatch(m, 'UPDATE_PERIOD')}
                                  className="rounded-lg px-2 py-1 text-[11px] font-semibold text-white"
                                  style={{ backgroundColor: 'var(--brand-primary)' }}
                                >
                                  Update DB Period
                                </button>
                              )}
                              <button
                                type="button"
                                disabled={submitting}
                                onClick={() => void handleResolvePeriodMismatch(m, 'KEEP_CONFIGURED')}
                                className="rounded-lg border px-2 py-1 text-[11px] font-medium"
                                style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                              >
                                Keep DB Timing
                              </button>
                            </div>
                          </div>
                          );
                        })}
                      </div>
                    </div>
                  )}
                </div>
              )}

              {bulkRegOpen && jobDetail.resolutionSummary && (
                <form onSubmit={(e) => void submitBulkRegistration(e)} className="rounded-xl border p-4 space-y-3" style={{ borderColor: 'var(--brand-primary)', backgroundColor: 'var(--bg-main)' }}>
                  <div className="flex items-center justify-between">
                    <h4 className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                      Bulk Register &amp; Link Missing Academic Records
                    </h4>
                    <button type="button" onClick={() => setBulkRegOpen(false)} className="text-xs underline">
                      Close
                    </button>
                  </div>
                  <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                    Existing records are automatically detected and linked instead of creating duplicates.
                  </p>
                  <div className="space-y-2 max-h-64 overflow-y-auto text-xs">
                    {jobDetail.resolutionSummary.missingSubjects.map((item) => {
                      const key = `SUBJECT:${item.rawValue}`;
                      const code = (bulkSubjCodes[key] ?? item.rawValue).trim().toUpperCase();
                      const existing = subjects.find((s) => s.code.toUpperCase() === code);
                      return (
                        <div key={key} className="grid grid-cols-1 sm:grid-cols-5 gap-2 items-center rounded-lg border p-2" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--surface-card)' }}>
                          <label className="flex items-center gap-1.5 font-medium">
                            <input type="checkbox" checked={Boolean(bulkRegSelected[key])} onChange={(e) => setBulkRegSelected((p) => ({ ...p, [key]: e.target.checked }))} />
                            <span>SUBJECT</span>
                          </label>
                          <input value={bulkSubjCodes[key] ?? ''} onChange={(e) => setBulkSubjCodes((p) => ({ ...p, [key]: e.target.value }))} placeholder="Code" className="rounded border px-2 py-1" />
                          <input value={bulkSubjNames[key] ?? ''} onChange={(e) => setBulkSubjNames((p) => ({ ...p, [key]: e.target.value }))} placeholder="Subject Name" className="rounded border px-2 py-1" />
                          <select value={bulkSubjTypes[key] ?? 'THEORY'} onChange={(e) => setBulkSubjTypes((p) => ({ ...p, [key]: e.target.value as SubjectType }))} className="rounded border px-2 py-1">
                            {SUBJECT_TYPE_OPTIONS.map((st) => (
                              <option key={st} value={st}>{st}</option>
                            ))}
                          </select>
                          <span className="text-[11px]" style={{ color: existing ? 'var(--status-warning)' : 'var(--status-success)' }}>
                            {existing ? `Exists (${existing.code}) — Will Link` : 'New — Will Register'}
                          </span>
                        </div>
                      );
                    })}
                    {jobDetail.resolutionSummary.missingClassrooms.map((item) => {
                      const key = `CLASSROOM:${item.rawValue}`;
                      const existing = classrooms.find((c) => c.roomCode.toUpperCase() === item.rawValue.trim().toUpperCase());
                      return (
                        <div key={key} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border p-2" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--surface-card)' }}>
                          <label className="flex items-center gap-1.5 font-medium">
                            <input type="checkbox" checked={Boolean(bulkRegSelected[key])} onChange={(e) => setBulkRegSelected((p) => ({ ...p, [key]: e.target.checked }))} />
                            <span>CLASSROOM: {item.rawValue}</span>
                          </label>
                          <span className="text-[11px]" style={{ color: existing ? 'var(--status-warning)' : 'var(--status-success)' }}>
                            {existing ? `Exists (${existing.roomCode}) — Will Link` : 'New — Will Register'}
                          </span>
                        </div>
                      );
                    })}
                    {jobDetail.resolutionSummary.missingPeriods.map((item) => {
                      const key = `PERIOD:${item.rawValue}`;
                      const numMatch = item.rawValue.match(/\d+/);
                      const pNum = numMatch ? Number(numMatch[0]) : 0;
                      const existing = periods.find((p) => p.periodNumber === pNum);
                      return (
                        <div key={key} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border p-2" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--surface-card)' }}>
                          <label className="flex items-center gap-1.5 font-medium">
                            <input type="checkbox" checked={Boolean(bulkRegSelected[key])} onChange={(e) => setBulkRegSelected((p) => ({ ...p, [key]: e.target.checked }))} />
                            <span>PERIOD: {item.rawValue} ({item.startTimeHint?.slice(0, 5) ?? '?'}–{item.endTimeHint?.slice(0, 5) ?? '?'})</span>
                          </label>
                          <span className="text-[11px]" style={{ color: existing ? 'var(--status-warning)' : 'var(--status-success)' }}>
                            {existing ? `Exists (P${existing.periodNumber}) — Will Link` : 'New — Will Register'}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                  <button
                    type="submit"
                    disabled={submitting}
                    className="rounded-xl px-4 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                    style={{ backgroundColor: 'var(--brand-primary)' }}
                  >
                    Register &amp; Link Selected + Revalidate
                  </button>
                </form>
              )}

              {regModal && (
                <form onSubmit={(e) => void submitRegistrationAndRevalidate(e)} className="rounded-xl border p-4 space-y-3" style={{ borderColor: 'var(--brand-primary)', backgroundColor: 'var(--bg-main)' }}>
                  <div className="flex items-center justify-between">
                    <h4 className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                      Register Missing {regModal.category}: &ldquo;{regModal.rawValue}&rdquo; ({regModal.occurrenceCount} slot{regModal.occurrenceCount > 1 ? 's' : ''})
                    </h4>
                    <button type="button" onClick={() => setRegModal(null)} className="text-xs underline">
                      Cancel
                    </button>
                  </div>

                  {regModal.category === 'SUBJECT' && (() => {
                    const dupSubject = subjects.find((s) => s.code.toUpperCase() === regSubjCode.trim().toUpperCase());
                    return (
                      <div className="space-y-2">
                        {dupSubject && (
                          <div className="rounded-lg border p-2 text-xs flex items-center justify-between" style={{ borderColor: 'var(--status-warning)', color: 'var(--status-warning)' }}>
                            <span>Subject code <strong>{dupSubject.code}</strong> already exists ({dupSubject.name}).</span>
                            <button type="button" onClick={() => void linkExistingAndClose('SUBJECT', regModal.rawValue, dupSubject.id)} className="underline font-semibold">
                              Link Existing Instead
                            </button>
                          </div>
                        )}
                        <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 text-xs">
                          <input placeholder="Actual Subject Code (e.g. 1BCS301)" value={regSubjCode} onChange={(e) => setRegSubjCode(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input placeholder="Subject Name" value={regSubjName} onChange={(e) => setRegSubjName(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input type="number" min={1} max={10} value={regSubjCredits} onChange={(e) => setRegSubjCredits(Number(e.target.value))} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <select value={regSubjType} onChange={(e) => setRegSubjType(e.target.value as SubjectType)} className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                            {SUBJECT_TYPE_OPTIONS.map((st) => (
                              <option key={st} value={st}>{st}</option>
                            ))}
                          </select>
                        </div>
                      </div>
                    );
                  })()}

                  {regModal.category === 'FACULTY' && (() => {
                    const selectedDept = depts.find((d) => d.id === (jobDetail.job.departmentId || deptId));
                    const selectedYear = years.find((y) => y.id === (jobDetail.job.academicYearId || yearId));
                    const selectedSem = sems.find((s) => s.id === (jobDetail.job.semesterId || semId));
                    const selectedSec = secs.find((s) => s.id === (jobDetail.job.sectionId || secId));
                    const dupTeacher = teachers.find(
                      (t) =>
                        t.id === regExistingTeacherId
                        || (regFacultyId.trim() && t.facultyId.toUpperCase() === regFacultyId.trim().toUpperCase())
                        || (regEmail.trim() && t.email.toLowerCase() === regEmail.trim().toLowerCase()),
                    );
                    return (
                      <div className="space-y-2.5 text-xs">
                        <div className="rounded-lg border px-2.5 py-1.5 text-[11px]" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
                          Prefilled Context: <strong>{selectedYear?.yearLabel ?? 'Year'}</strong> · <strong>{selectedDept?.code ?? 'Select Dept'}</strong> · <strong>Sem {selectedSem?.semesterNumber ?? '?'}</strong> · <strong>Sec {selectedSec?.sectionName ?? '?'}</strong> · Account created as <code>PENDING_ACTIVATION</code>
                        </div>
                        {dupTeacher && (
                          <div className="rounded-lg border p-2 flex flex-wrap items-center justify-between gap-2" style={{ borderColor: 'var(--status-warning)', color: 'var(--status-warning)' }}>
                            <span>
                              Existing teacher matched: <strong>{dupTeacher.facultyId} — {dupTeacher.firstName} {dupTeacher.lastName}</strong> ({dupTeacher.email}). Avoid duplicate accounts.
                            </span>
                            <button
                              type="button"
                              disabled={submitting}
                              onClick={() => void assignExistingTeacherAndRevalidate()}
                              className="rounded-lg px-2.5 py-1 text-[11px] font-semibold text-white"
                              style={{ backgroundColor: 'var(--status-warning)' }}
                            >
                              Link Existing &amp; Assign Selected Subjects
                            </button>
                          </div>
                        )}
                        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
                          <input placeholder="Faculty ID (e.g. FAC301)" value={regFacultyId} onChange={(e) => setRegFacultyId(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input placeholder="First Name" value={regFirstName} onChange={(e) => setRegFirstName(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input placeholder="Last Name" value={regLastName} onChange={(e) => setRegLastName(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input type="email" placeholder="Institutional Email" value={regEmail} onChange={(e) => setRegEmail(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input placeholder="Mobile (+91...)" value={regMobile} onChange={(e) => setRegMobile(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input placeholder="Designation" value={regDesignation} onChange={(e) => setRegDesignation(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                        </div>
                        <div className="space-y-2">
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <div className="font-medium" style={{ color: 'var(--text-primary)' }}>
                              Subjects Taught in This Section ({subjectCandidates.length} available: existing + extracted):
                            </div>
                            <input
                              type="search"
                              placeholder="Search subject code or label..."
                              value={regSubjectSearch}
                              onChange={(e) => setRegSubjectSearch(e.target.value)}
                              className="rounded-lg border px-2 py-1 text-[11px] w-56"
                              style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                            />
                          </div>
                          <div className="flex flex-wrap gap-2 max-h-40 overflow-y-auto p-2 rounded-lg border" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--surface-card)' }}>
                            {subjectCandidates
                              .filter((c) => {
                                const q = regSubjectSearch.trim().toLowerCase();
                                if (!q) return true;
                                return (
                                  c.rawLabel.toLowerCase().includes(q)
                                  || c.code.toLowerCase().includes(q)
                                  || c.name.toLowerCase().includes(q)
                                );
                              })
                              .map((c) => {
                                const badgeText =
                                  c.status === 'EXISTING'
                                    ? 'Existing subject'
                                    : c.status === 'NEW_DETECTED'
                                      ? 'Newly detected subject'
                                      : c.status === 'UNCERTAIN_OCR'
                                        ? 'Uncertain OCR match'
                                        : 'Needs administrator verification';
                                const badgeColor =
                                  c.status === 'EXISTING'
                                    ? 'var(--status-success)'
                                    : c.status === 'NEW_DETECTED'
                                      ? 'var(--brand-primary)'
                                      : c.status === 'UNCERTAIN_OCR'
                                        ? 'var(--status-warning)'
                                        : 'var(--status-error)';
                                return (
                                  <label
                                    key={c.key}
                                    className="inline-flex items-center gap-1.5 px-2 py-1 rounded border text-[11px]"
                                    style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                  >
                                    <input
                                      type="checkbox"
                                      checked={regSelectedCandidateKeys.includes(c.key)}
                                      onChange={() => toggleAssignSubject(c.key)}
                                    />
                                    <span className="font-medium">
                                      {c.code || c.rawLabel}
                                      {c.name && c.name !== c.code ? ` — ${c.name}` : ''}
                                    </span>
                                    <span className="rounded px-1.5 py-0.5 text-[10px] font-semibold" style={{ color: badgeColor, border: '1px solid currentColor' }}>
                                      {badgeText}
                                    </span>
                                    {c.isNonTeachingActivity && (
                                      <span className="text-[10px]" style={{ color: 'var(--text-secondary)' }}>(Activity)</span>
                                    )}
                                  </label>
                                );
                              })}
                          </div>
                          {regSelectedCandidateKeys.some((k) => k.startsWith('OCR:')) && (
                            <div className="rounded-lg border p-2.5 space-y-2" style={{ borderColor: 'var(--brand-primary)', backgroundColor: 'var(--surface-card)' }}>
                              <div className="text-[11px] font-semibold" style={{ color: 'var(--text-primary)' }}>
                                Unregistered Subject Verification (will be registered before faculty assignment):
                              </div>
                              {regSelectedCandidateKeys
                                .filter((k) => k.startsWith('OCR:'))
                                .map((k) => {
                                  const candidate = subjectCandidates.find((c) => c.key === k);
                                  const draft = regSubjectDrafts[k] ?? {
                                    code: candidate?.code ?? '',
                                    name: candidate?.name ?? '',
                                    credits: candidate?.suggestedType === 'LABORATORY' ? 2 : 4,
                                    subjectType: candidate?.suggestedType ?? 'THEORY',
                                  };
                                  return (
                                    <div key={k} className="grid grid-cols-1 sm:grid-cols-5 gap-2 items-center text-[11px]">
                                      <span className="font-medium truncate" title={candidate?.rawLabel}>
                                        OCR: {candidate?.rawLabel}
                                      </span>
                                      <input
                                        placeholder="Subject Code (required)"
                                        value={draft.code}
                                        onChange={(e) => setRegSubjectDrafts((p) => ({ ...p, [k]: { ...draft, code: e.target.value } }))}
                                        className="rounded border px-2 py-1"
                                        style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                      />
                                      <input
                                        placeholder="Subject Name (required)"
                                        value={draft.name}
                                        onChange={(e) => setRegSubjectDrafts((p) => ({ ...p, [k]: { ...draft, name: e.target.value } }))}
                                        className="rounded border px-2 py-1"
                                        style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                      />
                                      <input
                                        type="number"
                                        min={1}
                                        max={10}
                                        value={draft.credits}
                                        onChange={(e) => setRegSubjectDrafts((p) => ({ ...p, [k]: { ...draft, credits: Number(e.target.value) } }))}
                                        className="rounded border px-2 py-1"
                                        style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                      />
                                      <select
                                        value={draft.subjectType}
                                        onChange={(e) => setRegSubjectDrafts((p) => ({ ...p, [k]: { ...draft, subjectType: e.target.value as SubjectType } }))}
                                        className="rounded border px-2 py-1"
                                        style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                                      >
                                        {SUBJECT_TYPE_OPTIONS.map((st) => (
                                          <option key={st} value={st}>{st}</option>
                                        ))}
                                      </select>
                                    </div>
                                  );
                                })}
                            </div>
                          )}
                        </div>
                        <label className="inline-flex items-center gap-1.5" style={{ color: 'var(--text-secondary)' }}>
                          <input type="checkbox" disabled={isPlaceholderFacultyLabel(regModal.rawValue)} checked={!isPlaceholderFacultyLabel(regModal.rawValue) && regSaveFacultyAlias} onChange={(e) => setRegSaveFacultyAlias(e.target.checked)} />
                          Save &ldquo;{regModal.rawValue}&rdquo; as a faculty alias so all repeated slots resolve automatically
                        </label>
                      </div>
                    );
                  })()}

                  {regModal.category === 'CLASSROOM' && (() => {
                    const dupRoom = classrooms.find((c) => c.roomCode.toUpperCase() === regRoomCode.trim().toUpperCase());
                    return (
                      <div className="space-y-2">
                        {dupRoom && (
                          <div className="rounded-lg border p-2 text-xs flex items-center justify-between" style={{ borderColor: 'var(--status-warning)', color: 'var(--status-warning)' }}>
                            <span>Classroom <strong>{dupRoom.roomCode}</strong> already exists ({dupRoom.roomName}).</span>
                            <button type="button" onClick={() => void linkExistingAndClose('CLASSROOM', regModal.rawValue, dupRoom.id)} className="underline font-semibold">
                              Link Existing Instead
                            </button>
                          </div>
                        )}
                        <div className="grid grid-cols-1 sm:grid-cols-5 gap-2 text-xs">
                          <input placeholder="Room Code" value={regRoomCode} onChange={(e) => setRegRoomCode(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input placeholder="Room Name" value={regRoomName} onChange={(e) => setRegRoomName(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input placeholder="Building" value={regBuilding} onChange={(e) => setRegBuilding(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <select value={regRoomType} onChange={(e) => setRegRoomType(e.target.value as 'CLASSROOM' | 'LAB')} className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                            <option value="CLASSROOM">CLASSROOM</option>
                            <option value="LAB">LAB</option>
                          </select>
                          <input type="number" min={1} max={500} value={regCapacity} onChange={(e) => setRegCapacity(Number(e.target.value))} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                        </div>
                      </div>
                    );
                  })()}

                  {regModal.category === 'PERIOD' && (() => {
                    const dupPeriod = periods.find((p) => p.periodNumber === regPeriodNum);
                    const overlapPeriod = periods.find((p) => regStartTime < p.endTime.slice(0, 5) && regEndTime > p.startTime.slice(0, 5));
                    return (
                      <div className="space-y-2">
                        {(dupPeriod || overlapPeriod) && (
                          <div className="rounded-lg border p-2 text-xs flex items-center justify-between" style={{ borderColor: 'var(--status-warning)', color: 'var(--status-warning)' }}>
                            <span>
                              {dupPeriod
                                ? `Period P${dupPeriod.periodNumber} (${dupPeriod.startTime.slice(0, 5)}–${dupPeriod.endTime.slice(0, 5)}) already exists.`
                                : `Timing overlaps existing P${overlapPeriod?.periodNumber} (${overlapPeriod?.startTime.slice(0, 5)}–${overlapPeriod?.endTime.slice(0, 5)}).`}
                            </span>
                            {dupPeriod && (
                              <button type="button" onClick={() => void linkExistingAndClose('PERIOD', regModal.rawValue, dupPeriod.id)} className="underline font-semibold">
                                Link Existing P{dupPeriod.periodNumber}
                              </button>
                            )}
                          </div>
                        )}
                        <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 text-xs">
                          <input type="number" min={1} max={12} value={regPeriodNum} onChange={(e) => setRegPeriodNum(Number(e.target.value))} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input placeholder="Period Label" value={regPeriodLabel} onChange={(e) => setRegPeriodLabel(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input type="time" value={regStartTime} onChange={(e) => setRegStartTime(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                          <input type="time" value={regEndTime} onChange={(e) => setRegEndTime(e.target.value)} required className="rounded-lg border px-2.5 py-1.5" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                        </div>
                      </div>
                    );
                  })()}

                  <label className="flex items-center gap-2 text-xs" style={{ color: 'var(--text-primary)' }}>
                    <input type="checkbox" checked={regConfirmed} onChange={(e) => setRegConfirmed(e.target.checked)} />
                    I confirm these academic details are accurate and should be saved to PostgreSQL.
                  </label>
                  <button
                    type="submit"
                    disabled={submitting || !regConfirmed}
                    className="rounded-xl px-4 py-1.5 text-xs font-semibold text-white disabled:opacity-50"
                    style={{ backgroundColor: 'var(--brand-primary)' }}
                  >
                    Confirm &amp; Register + Revalidate
                  </button>
                </form>
              )}
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
              {/* Side-by-side Original Document Preview */}
              <div className="bento-card p-4 lg:col-span-4 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h4 className="text-xs font-semibold flex items-center gap-1.5" style={{ color: 'var(--text-primary)' }}>
                    <FileText className="h-4 w-4" /> Original Source Document
                  </h4>
                  {(jobDetail.job.sourceFormat === 'PNG' || jobDetail.job.sourceFormat === 'JPEG' || jobDetail.job.sourceFormat === 'WEBP' || jobDetail.job.sourceFormat === 'PDF') && (
                    <div className="flex flex-wrap items-center gap-1.5 text-[11px]">
                      <button
                        type="button"
                        onClick={() => setPreviewZoom((z) => (z >= 1.75 ? 1 : Number((z + 0.25).toFixed(2))))}
                        className="rounded-lg border px-2 py-0.5"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                      >
                        Zoom {Math.round(previewZoom * 100)}%
                      </button>
                      <button
                        type="button"
                        onClick={() => setRotationDegrees((r) => (r + 90) % 360)}
                        className="rounded-lg border px-2 py-0.5"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                      >
                        Rotate ({rotationDegrees}°)
                      </button>
                    </div>
                  )}
                </div>

                {(jobDetail.job.sourceFormat === 'PNG' || jobDetail.job.sourceFormat === 'JPEG' || jobDetail.job.sourceFormat === 'WEBP' || jobDetail.job.sourceFormat === 'PDF') && (
                  <div className="flex flex-wrap items-center gap-2 text-[11px]">
                    <select
                      aria-label="Crop Region"
                      value={cropPreset}
                      onChange={(e) => setCropPreset(e.target.value as 'full' | 'table-center' | 'upper-half')}
                      className="rounded-lg border px-2 py-1"
                      style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                    >
                      <option value="full">Full Page</option>
                      <option value="table-center">Crop Center Table</option>
                      <option value="upper-half">Crop Upper Half</option>
                    </select>
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => void handleReprocess()}
                      className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1 font-semibold text-white disabled:opacity-50"
                      style={{ backgroundColor: 'var(--brand-primary)' }}
                    >
                      <RefreshCw className="h-3 w-3" /> Reprocess
                    </button>
                  </div>
                )}

                {jobDetail.job.sourceFormat === 'PNG' || jobDetail.job.sourceFormat === 'JPEG' || jobDetail.job.sourceFormat === 'WEBP' ? (
                  <div className="overflow-auto max-h-[520px] rounded-xl border" style={{ borderColor: 'var(--border-subtle)' }}>
                    <img
                      src={`${getApiBaseUrl()}/admin/timetables/intelligent-import/jobs/${jobDetail.job.id}/source`}
                      alt="Uploaded timetable document"
                      className="w-full object-contain transition-transform"
                      style={{
                        transform: `scale(${previewZoom}) rotate(${rotationDegrees}deg)`,
                        transformOrigin: 'center center',
                      }}
                    />
                  </div>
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
                      <select
                        value={editSubjectId}
                        onChange={(e) => {
                          const val = e.target.value;
                          setEditSubjectId(val);
                          if (val.startsWith('OCR:')) {
                            const cand = subjectCandidates.find((c) => c.key === val);
                            setEditInlineSubjCode(cand?.code ?? '');
                            setEditInlineSubjName(cand?.name ?? '');
                            setEditInlineSubjCredits(cand?.suggestedType === 'LABORATORY' ? 2 : 4);
                            setEditInlineSubjType(cand?.suggestedType ?? 'THEORY');
                          }
                        }}
                        className="rounded-xl border px-2.5 py-1.5"
                        style={{ backgroundColor: 'var(--bg-main)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
                      >
                        <option value="">Select Subject</option>
                        <optgroup label="Existing Registered Subjects">
                          {subjects.map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}
                        </optgroup>
                        {subjectCandidates.some((c) => c.subjectId === null) && (
                          <optgroup label="Extracted from Timetable (Unregistered — Verify Inline)">
                            {subjectCandidates
                              .filter((c) => c.subjectId === null)
                              .map((c) => (
                                <option key={c.key} value={c.key}>
                                  {c.rawLabel}{c.name && c.name !== c.rawLabel ? ` — ${c.name}` : ''} ({c.status === 'NEEDS_VERIFICATION' ? 'Needs verification' : 'Detected'})
                                </option>
                              ))}
                          </optgroup>
                        )}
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
                        {CLASS_TYPE_OPTIONS.map((ct) => (
                          <option key={ct} value={ct}>{ct.replaceAll('_', ' ')}</option>
                        ))}
                      </select>
                    </div>
                    {assignments.length > 0 && !editBreak && (
                      <div className="rounded-lg border p-2.5 space-y-1.5 text-xs" style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}>
                        <span className="font-medium" style={{ color: 'var(--text-secondary)' }}>
                          Additional Co-Faculty (for &quot;+&quot; laboratory / project slots):
                        </span>
                        <div className="flex flex-wrap gap-2">
                          {assignments
                            .filter((a) => a.id !== editAssignmentId)
                            .map((a) => {
                              const checked = editAdditionalFacultyIds.includes(a.id);
                              return (
                                <label key={a.id} className="inline-flex items-center gap-1 rounded border px-2 py-1 cursor-pointer" style={{ borderColor: 'var(--border-subtle)' }}>
                                  <input
                                    type="checkbox"
                                    checked={checked}
                                    onChange={(ev) =>
                                      setEditAdditionalFacultyIds((prev) =>
                                        ev.target.checked ? [...prev, a.id] : prev.filter((x) => x !== a.id),
                                      )
                                    }
                                  />
                                  <span>{a.facultyId} ({a.teacherName})</span>
                                </label>
                              );
                            })}
                        </div>
                      </div>
                    )}
                    {ACTIVITY_CLASS_TYPES.includes(editClassType) && !editAssignmentId && !editBreak && (
                      <label className="flex items-center gap-2 text-xs cursor-pointer" style={{ color: 'var(--text-primary)' }}>
                        <input
                          type="checkbox"
                          checked={editConfirmNoFaculty}
                          disabled={
                            activityPolicies.length > 0 &&
                            !activityPolicies.find((p) => p.classType === editClassType)?.allowWithoutFaculty
                          }
                          onChange={(e) => setEditConfirmNoFaculty(e.target.checked)}
                        />
                        <span>
                          Confirm scheduling {editClassType.replaceAll('_', ' ')} without faculty (institutional policy confirmation)
                        </span>
                      </label>
                    )}
                    {editSubjectId.startsWith('OCR:') && (
                      <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 text-xs rounded-lg border p-2.5" style={{ borderColor: 'var(--brand-primary)', backgroundColor: 'var(--bg-main)' }}>
                        <input placeholder="Verify Subject Code" value={editInlineSubjCode} onChange={(e) => setEditInlineSubjCode(e.target.value)} required className="rounded-lg border px-2 py-1" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                        <input placeholder="Verify Subject Name" value={editInlineSubjName} onChange={(e) => setEditInlineSubjName(e.target.value)} required className="rounded-lg border px-2 py-1" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                        <input type="number" min={1} max={10} value={editInlineSubjCredits} onChange={(e) => setEditInlineSubjCredits(Number(e.target.value))} required className="rounded-lg border px-2 py-1" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }} />
                        <select value={editInlineSubjType} onChange={(e) => setEditInlineSubjType(e.target.value as SubjectType)} className="rounded-lg border px-2 py-1" style={{ backgroundColor: 'var(--surface-card)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}>
                          {SUBJECT_TYPE_OPTIONS.map((st) => (
                            <option key={st} value={st}>{st}</option>
                          ))}
                        </select>
                      </div>
                    )}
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

        {mode === 'intelligent' && recentJobs.length > 0 && (
          <div className="bento-card p-4 sm:p-5 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Recent Intelligent Import Jobs ({recentJobs.length})
              </h3>
              <button
                type="button"
                onClick={() => void loadRecentJobs()}
                className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 text-xs font-medium min-h-[40px] sm:min-h-0"
                style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <RefreshCw className="h-3.5 w-3.5" /> Refresh
              </button>
            </div>
            <div className="space-y-2">
              {recentJobs.map((j) => (
                <div
                  key={j.id}
                  className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 rounded-xl border p-3 text-xs"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div className="space-y-0.5 min-w-0">
                    <p className="font-semibold truncate" style={{ color: 'var(--text-primary)' }}>
                      {j.originalFilename} ({j.sourceFormat}) — {j.jobStatus}
                    </p>
                    <p style={{ color: 'var(--text-secondary)' }}>
                      Progress: {j.progressPercent}% · Method: {j.extractionMethod ?? 'Pending'} · By {j.createdBy}
                    </p>
                    {j.errorMessage && (
                      <p style={{ color: 'var(--status-error)' }}>{j.errorMessage}</p>
                    )}
                  </div>
                  <div className="flex flex-wrap items-center gap-2 shrink-0">
                    <button
                      type="button"
                      onClick={() => void refreshActiveJob(j.id).catch((err) => setError(err instanceof Error ? err.message : 'Failed to open job.'))}
                      className="rounded-xl border px-3 py-1.5 font-semibold min-h-[44px] sm:min-h-0"
                      style={{ borderColor: 'var(--border-subtle)', color: 'var(--brand-primary)' }}
                    >
                      Open
                    </button>
                    {j.jobStatus !== 'PUBLISHED' && (
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() => setDiscardTargetJob({ id: j.id, filename: j.originalFilename, status: j.jobStatus })}
                        className="inline-flex items-center gap-1 rounded-xl border px-3 py-1.5 font-semibold min-h-[44px] sm:min-h-0"
                        style={{ borderColor: 'var(--border-subtle)', color: 'var(--status-error)' }}
                      >
                        <Trash2 className="h-3.5 w-3.5" /> Discard Import
                      </button>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}
      </div>

      <ConfirmActionDialog
        open={discardTargetJob !== null}
        busy={submitting}
        variant="danger"
        title="Discard Unsuccessful Timetable Import?"
        description={
          discardTargetJob
            ? `This permanently deletes the import job "${discardTargetJob.filename}" (${discardTargetJob.status}), its staged entries, and any temporary uploaded file, while recording an audit log. Published timetables, attendance, marks, and student records are never touched.`
            : ''
        }
        confirmLabel="Confirm Discard"
        onConfirm={() => void confirmDiscardJob()}
        onCancel={() => setDiscardTargetJob(null)}
      />
    </AuthenticatedShell>
  );
}
