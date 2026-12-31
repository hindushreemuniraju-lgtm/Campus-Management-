import { Link } from 'react-router-dom';
import { Award, BookOpen, CalendarClock, ClipboardCheck } from 'lucide-react';
import { classifyAttendanceExact, getBandMeta, VTU_MIN_ATTENDANCE_PERCENTAGE } from '../../utils/attendancePolicy';
import type { StudentDashboardViewProps } from './dashboardTypes';

export function MobileStudentDashboard({ data, todaySchedule, attendance, marks }: StudentDashboardViewProps) {
  const active = data.profile.activeEnrollment;
  const minThresh = attendance?.minimumThresholdPercentage ?? VTU_MIN_ATTENDANCE_PERCENTAGE;
  const band = attendance?.hasAttendance
    ? attendance.policyBand
      ? getBandMeta(attendance.policyBand)
      : classifyAttendanceExact(attendance.totalPresent, attendance.totalConductedSessions, minThresh)
    : null;

  return (
    <div data-testid="mobile-student-dashboard" className="space-y-4">
      <div className="bento-card p-4 space-y-2">
        <div className="flex items-center justify-between gap-2">
          <span className="text-[11px] font-semibold uppercase tracking-wide" style={{ color: 'var(--brand-primary)' }}>
            {data.profile.usn}
          </span>
          <span className="rounded-full px-2 py-0.5 text-[11px] font-semibold border" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
            {active ? `${active.departmentCode} · Sem ${active.semesterNumber} ${active.sectionName}` : 'Pending Section'}
          </span>
        </div>
        <h2 className="text-lg font-bold leading-snug" style={{ color: 'var(--text-primary)' }}>
          {data.profile.fullName}
        </h2>
      </div>

      {/* Quick Action Grid (Touch >= 44px) */}
      <div className="grid grid-cols-2 gap-3">
        <Link
          to="/student/timetable"
          className="bento-card p-3.5 min-h-[68px] flex flex-col justify-between"
        >
          <CalendarClock className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
          <div>
            <p className="text-xs font-bold" style={{ color: 'var(--text-primary)' }}>Today&apos;s Classes</p>
            <p className="text-[11px] truncate" style={{ color: 'var(--text-secondary)' }}>
              {todaySchedule?.nextClass
                ? `${todaySchedule.nextClass.subjectCode} @ ${todaySchedule.nextClass.startTime.slice(0, 5)}`
                : todaySchedule?.slots?.length
                  ? `${todaySchedule.slots.length} scheduled`
                  : 'View timetable'}
            </p>
          </div>
        </Link>

        <Link
          to="/student/attendance"
          className="bento-card p-3.5 min-h-[68px] flex flex-col justify-between"
        >
          <ClipboardCheck className="h-4 w-4" style={{ color: band?.colorVar ?? 'var(--brand-primary)' }} />
          <div>
            <p className="text-xs font-bold" style={{ color: 'var(--text-primary)' }}>Attendance</p>
            <p className="text-[11px] font-semibold truncate" style={{ color: band?.colorVar ?? 'var(--text-secondary)' }}>
              {attendance?.hasAttendance
                ? `${Number(attendance.overallPercentage).toFixed(1)}% · ${band?.label ?? ''}`
                : 'No Attendance Recorded'}
            </p>
          </div>
        </Link>

        <Link
          to="/student/marks"
          className="bento-card p-3.5 min-h-[68px] flex flex-col justify-between"
        >
          <Award className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
          <div>
            <p className="text-xs font-bold" style={{ color: 'var(--text-primary)' }}>Internal Marks</p>
            <p className="text-[11px] truncate" style={{ color: 'var(--text-secondary)' }}>
              {marks?.hasPublishedMarks
                ? `${Number(marks.overallAveragePercentage).toFixed(1)}% Avg (${marks.publishedAssessmentsCount})`
                : 'No published marks'}
            </p>
          </div>
        </Link>

        <Link
          to="/student/subjects"
          className="bento-card p-3.5 min-h-[68px] flex flex-col justify-between"
        >
          <BookOpen className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
          <div>
            <p className="text-xs font-bold" style={{ color: 'var(--text-primary)' }}>Subjects</p>
            <p className="text-[11px] truncate" style={{ color: 'var(--text-secondary)' }}>
              {data.registeredSubjectsCount} registered
            </p>
          </div>
        </Link>
      </div>

      {attendance?.hasSubjectShortage && (
        <div
          role="alert"
          className="rounded-xl border p-3 text-xs font-semibold"
          style={{ borderColor: 'var(--status-error)', color: 'var(--status-error)', backgroundColor: 'var(--bg-card)' }}
        >
          Attendance Shortage in {attendance.shortageSubjectsCount ?? 1} subject(s) below {minThresh}%.
        </div>
      )}

      <div className="bento-card p-4 space-y-2.5">
        <div className="flex items-center justify-between">
          <h3 className="text-xs font-bold uppercase tracking-wide" style={{ color: 'var(--text-secondary)' }}>
            Section Subjects
          </h3>
          <Link to="/student/subjects" className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
            See all →
          </Link>
        </div>
        {data.subjects.length === 0 ? (
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            No subjects assigned to your active section yet.
          </p>
        ) : (
          <div className="space-y-2">
            {data.subjects.slice(0, 4).map((s) => (
              <div key={`${s.subjectCode}-${s.facultyId}`} className="rounded-xl border px-3 py-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
                <p className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                  {s.subjectCode} — {s.subjectName}
                </p>
                <p className="text-[11px] mt-0.5" style={{ color: 'var(--text-secondary)' }}>
                  {s.lecturerName} · {s.credits} Cr
                </p>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
