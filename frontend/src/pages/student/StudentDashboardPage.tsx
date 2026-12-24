import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Award,
  BookOpen,
  CalendarClock,
  ClipboardCheck,
  RefreshCw,
} from 'lucide-react';
import { AuthenticatedShell } from '../../components/layout/AuthenticatedShell';
import { STUDENT_NAV_ITEMS } from '../../components/layout/roleNavItems';
import { StatCard } from '../../components/dashboard/StatCard';
import { useAuth } from '../../context/authContextValue';
import { apiRequest } from '../../services/apiClient';
import type { StudentTimetableResponse } from '../../types/timetable';
import type { StudentAttendanceSummaryDto } from '../../types/attendance';
import type { StudentMarksSummaryDto } from '../../types/examination';
import { classifyAttendanceExact, getBandMeta, VTU_MIN_ATTENDANCE_PERCENTAGE } from '../../utils/attendancePolicy';

export interface ActiveEnrollmentView {
  departmentCode: string;
  departmentName: string;
  academicYearLabel: string;
  semesterNumber: number;
  sectionName: string;
  enrolledOn: string;
  active: boolean;
}

export interface StudentSubjectView {
  subjectCode: string;
  subjectName: string;
  credits: number;
  subjectType: string;
  lecturerName: string;
  facultyId: string;
}

export interface StudentProfileView {
  studentId: string;
  usn: string;
  fullName: string;
  email: string;
  mobileNumber: string;
  status: string;
  activeEnrollment: ActiveEnrollmentView | null;
  enrollmentHistory: ActiveEnrollmentView[];
}

interface StudentDashboardData {
  profile: StudentProfileView;
  registeredSubjectsCount: number;
  subjects: StudentSubjectView[];
}

export function StudentDashboardPage() {
  const { user } = useAuth();
  const [data, setData] = useState<StudentDashboardData | null>(null);
  const [todaySchedule, setTodaySchedule] = useState<StudentTimetableResponse | null>(null);
  const [attendance, setAttendance] = useState<StudentAttendanceSummaryDto | null>(null);
  const [marks, setMarks] = useState<StudentMarksSummaryDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [res, sched, att, mk] = await Promise.all([
        apiRequest<StudentDashboardData>('/student/dashboard'),
        apiRequest<StudentTimetableResponse>('/student/timetable/today').catch(() => null),
        apiRequest<StudentAttendanceSummaryDto>('/student/attendance/summary').catch(() => null),
        apiRequest<StudentMarksSummaryDto>('/student/marks/summary').catch(() => null),
      ]);
      setData(res);
      setTodaySchedule(sched);
      setAttendance(att);
      setMarks(mk);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load student dashboard.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const active = data?.profile.activeEnrollment;

  return (
    <AuthenticatedShell
      roleTitle="Student Portal"
      userTitle={data?.profile.fullName ?? user?.loginIdentifier ?? 'Student'}
      navItems={STUDENT_NAV_ITEMS}
    >
      <div className="space-y-6">
        {loading && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            {[1, 2].map((n) => (
              <div key={n} className="bento-card h-28 animate-pulse" />
            ))}
          </div>
        )}

        {error && (
          <div role="alert" className="bento-card p-5 flex items-center justify-between gap-3" style={{ borderColor: 'var(--status-error)' }}>
            <span className="text-sm" style={{ color: 'var(--status-error)' }}>{error}</span>
            <button type="button" onClick={() => void load()} className="inline-flex items-center gap-1.5 rounded-xl px-3 py-1.5 text-xs font-semibold border">
              <RefreshCw className="h-3.5 w-3.5" /> Retry
            </button>
          </div>
        )}

        {data && (
          <>
            <div className="bento-card p-5 flex flex-wrap items-center justify-between gap-4">
              <div>
                <p className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  USN: {data.profile.usn} · Status: {data.profile.status}
                </p>
                <h2 className="text-xl font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>
                  {data.profile.fullName}
                </h2>
                <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                  {active
                    ? `${active.departmentCode} (${active.departmentName}) · ${active.academicYearLabel} · Semester ${active.semesterNumber} · Section ${active.sectionName}`
                    : 'No active section enrollment assigned yet'}
                </p>
              </div>
              <Link
                to="/student/subjects"
                className="rounded-xl px-3.5 py-2 text-xs font-semibold text-white"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                View Subjects & Lecturers
              </Link>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <StatCard
                label="Registered Subjects (Active Section)"
                value={data.registeredSubjectsCount}
                icon={BookOpen}
              />
              <StatCard
                label="Current Semester"
                value={active?.semesterNumber ?? 0}
                subtitle={active ? `${active.departmentCode} · Section ${active.sectionName}` : 'Pending enrollment'}
                icon={Award}
              />
            </div>

            <div className="bento-card p-5 space-y-3">
              <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                Section Subjects & Assigned Lecturers
              </h3>
              {data.subjects.length === 0 ? (
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  No subjects have been assigned to your active section yet.
                </p>
              ) : (
                <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
                  {data.subjects.map((s) => (
                    <div key={`${s.subjectCode}-${s.facultyId}`} className="rounded-xl border p-3.5 text-sm" style={{ borderColor: 'var(--border-subtle)' }}>
                      <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                        {s.subjectCode} — {s.subjectName}
                      </p>
                      <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                        Lecturer: {s.lecturerName} ({s.facultyId}) · {s.credits} Credits · {s.subjectType}
                      </p>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              <div className="bento-card p-5 space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                    <CalendarClock className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                    Today&apos;s Class Timetable
                  </div>
                  <Link to="/student/timetable" className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                    Full Timetable →
                  </Link>
                </div>
                {todaySchedule && !todaySchedule.published ? (
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                    Your section timetable has not been published yet.
                  </p>
                ) : todaySchedule?.nextClass ? (
                  <p className="text-xs" style={{ color: 'var(--text-primary)' }}>
                    Next: <strong>{todaySchedule.nextClass.subjectCode}</strong> ({todaySchedule.nextClass.startTime.slice(0, 5)}–{todaySchedule.nextClass.endTime.slice(0, 5)} · {todaySchedule.nextClass.classroomCode})
                  </p>
                ) : (
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                    {todaySchedule?.slots && todaySchedule.slots.length > 0
                      ? `${todaySchedule.slots.length} class(es) scheduled today.`
                      : 'No classes remaining for today.'}
                  </p>
                )}
              </div>
              <div className="bento-card p-5 space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                    <ClipboardCheck className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                    Live Attendance Summary
                  </div>
                  <Link to="/student/attendance" className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                    Full Attendance →
                  </Link>
                </div>
                {attendance?.hasAttendance ? (() => {
                  const minThresh = attendance.minimumThresholdPercentage ?? VTU_MIN_ATTENDANCE_PERCENTAGE;
                  const band = attendance.policyBand
                    ? getBandMeta(attendance.policyBand)
                    : classifyAttendanceExact(attendance.totalPresent, attendance.totalConductedSessions, minThresh);
                  return (
                    <div className="space-y-1">
                      <p className="text-xs" style={{ color: 'var(--text-primary)' }}>
                        Overall: <strong>{Number(attendance.overallPercentage).toFixed(2)}%</strong> ({attendance.totalPresent} / {attendance.totalConductedSessions} classes)
                      </p>
                      <p className="text-xs font-semibold" style={{ color: band.colorVar }}>
                        {band.label} (VTU {minThresh}% minimum)
                      </p>
                      {attendance.hasSubjectShortage && (
                        <p className="text-[11px] font-semibold" style={{ color: 'var(--status-error)' }}>
                          Attendance Shortage in {attendance.shortageSubjectsCount ?? 1} subject(s) — check subject-wise breakdown.
                        </p>
                      )}
                    </div>
                  );
                })() : (
                  <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                    No Attendance Recorded.
                  </p>
                )}
              </div>
            </div>

            <div className="bento-card p-5 space-y-2">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2 text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                  <Award className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
                  Published Internal Marks
                </div>
                <Link to="/student/marks" className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
                  Full Marks &amp; Analytics →
                </Link>
              </div>
              {marks?.hasPublishedMarks ? (
                <p className="text-xs" style={{ color: 'var(--text-primary)' }}>
                  {marks.publishedAssessmentsCount} published assessment(s) · Scored: {marks.scoredAssessmentsCount} · Absent: {marks.absentAssessmentsCount} · Normalized Avg (Scored):{' '}
                  <strong>{Number(marks.overallAveragePercentage).toFixed(2)}%</strong>
                </p>
              ) : (
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  No published internal marks yet.
                </p>
              )}
            </div>
          </>
        )}
      </div>
    </AuthenticatedShell>
  );
}
