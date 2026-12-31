import { Link } from 'react-router-dom';
import { Award, CalendarClock, ClipboardCheck, ClipboardList } from 'lucide-react';
import type { FacultyDashboardViewProps } from './dashboardTypes';

export function MobileFacultyDashboard({ data, todaySchedule }: FacultyDashboardViewProps) {
  return (
    <div data-testid="mobile-faculty-dashboard" className="space-y-4">
      <div className="bento-card p-4 space-y-1.5">
        <p className="text-[11px] font-semibold uppercase tracking-wide" style={{ color: 'var(--brand-primary)' }}>
          {data.profile.facultyId} · {data.profile.departmentCode}
        </p>
        <h2 className="text-lg font-bold leading-snug" style={{ color: 'var(--text-primary)' }}>
          {data.profile.fullName}
        </h2>
        <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
          {data.profile.designation} · {data.assignedSubjectsCount} subjects · {data.distinctAssignedStudentsCount} students
        </p>
      </div>

      <div className="grid grid-cols-2 gap-3">
        <Link to="/teacher/attendance" className="bento-card p-3.5 min-h-[68px] flex flex-col justify-between">
          <ClipboardCheck className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
          <div>
            <p className="text-xs font-bold" style={{ color: 'var(--text-primary)' }}>Mark Attendance</p>
            <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>Live class session</p>
          </div>
        </Link>

        <Link to="/teacher/marks" className="bento-card p-3.5 min-h-[68px] flex flex-col justify-between">
          <Award className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
          <div>
            <p className="text-xs font-bold" style={{ color: 'var(--text-primary)' }}>Internal Marks</p>
            <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>Entry &amp; publish</p>
          </div>
        </Link>

        <Link to="/teacher/timetable" className="bento-card p-3.5 min-h-[68px] flex flex-col justify-between">
          <CalendarClock className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
          <div>
            <p className="text-xs font-bold" style={{ color: 'var(--text-primary)' }}>Today&apos;s Classes</p>
            <p className="text-[11px] truncate" style={{ color: 'var(--text-secondary)' }}>
              {todaySchedule?.nextClass
                ? `${todaySchedule.nextClass.subjectCode} @ ${todaySchedule.nextClass.startTime.slice(0, 5)}`
                : `${todaySchedule?.slots?.length ?? 0} today`}
            </p>
          </div>
        </Link>

        <Link to="/teacher/adjustments" className="bento-card p-3.5 min-h-[68px] flex flex-col justify-between">
          <ClipboardList className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
          <div>
            <p className="text-xs font-bold" style={{ color: 'var(--text-primary)' }}>Class Swaps</p>
            <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>Substitutions</p>
          </div>
        </Link>
      </div>

      <div className="bento-card p-4 space-y-2.5">
        <div className="flex items-center justify-between">
          <h3 className="text-xs font-bold uppercase tracking-wide" style={{ color: 'var(--text-secondary)' }}>
            Assigned Sections
          </h3>
          <Link to="/teacher/assignments" className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
            All →
          </Link>
        </div>
        {data.assignments.length === 0 ? (
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No active subject assignments yet.</p>
        ) : (
          <div className="space-y-2">
            {data.assignments.slice(0, 4).map((a) => (
              <div key={a.assignmentId} className="rounded-xl border px-3 py-2.5" style={{ borderColor: 'var(--border-subtle)' }}>
                <p className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                  {a.subjectCode} — {a.subjectName}
                </p>
                <p className="text-[11px] mt-0.5" style={{ color: 'var(--text-secondary)' }}>
                  {a.departmentCode} · Sem {a.semesterNumber} · Sec {a.sectionName}
                </p>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
