import { Link } from 'react-router-dom';
import { BookOpen, CalendarClock, ClipboardCheck, UserCheck, Users } from 'lucide-react';
import { StatCard } from '../dashboard/StatCard';
import type { FacultyDashboardViewProps } from './dashboardTypes';

export function DesktopFacultyDashboard({ data, todaySchedule }: FacultyDashboardViewProps) {
  return (
    <div data-testid="desktop-faculty-dashboard" className="space-y-6">
      <div className="bento-card p-5 flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
            {data.profile.facultyId} · {data.profile.departmentCode} ({data.profile.departmentName})
          </p>
          <h2 className="text-xl font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>
            {data.profile.fullName}
          </h2>
          <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
            {data.profile.designation} · Status: {data.profile.status}
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link
            to="/teacher/assignments"
            className="rounded-xl px-3.5 py-2 text-xs font-semibold text-white"
            style={{ backgroundColor: 'var(--brand-primary)' }}
          >
            View Subjects
          </Link>
          <Link
            to="/teacher/students"
            className="rounded-xl border px-3.5 py-2 text-xs font-semibold"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
          >
            Assigned Students
          </Link>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <StatCard label="Assigned Subjects" value={data.assignedSubjectsCount} icon={BookOpen} />
        <StatCard label="Assigned Sections" value={data.assignedSectionsCount} icon={UserCheck} />
        <StatCard label="Distinct Assigned Students" value={data.distinctAssignedStudentsCount} icon={Users} />
      </div>

      <div className="bento-card p-5 space-y-3">
        <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
          Current Teaching Assignments
        </h3>
        {data.assignments.length === 0 ? (
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            No active subject assignments yet. Contact an administrator to assign sections.
          </p>
        ) : (
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
            {data.assignments.map((a) => (
              <div
                key={a.assignmentId}
                className="rounded-xl border p-3.5 text-sm"
                style={{ borderColor: 'var(--border-subtle)' }}
              >
                <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                  {a.subjectCode} — {a.subjectName}
                </p>
                <p className="text-xs mt-1" style={{ color: 'var(--text-secondary)' }}>
                  {a.departmentCode} · {a.academicYearLabel} · Sem {a.semesterNumber} · Section {a.sectionName} · {a.credits} Credits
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
              Today&apos;s Teaching Schedule
            </div>
            <Link to="/teacher/timetable" className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
              Full Timetable →
            </Link>
          </div>
          {todaySchedule?.nextClass ? (
            <p className="text-xs" style={{ color: 'var(--text-primary)' }}>
              Next: <strong>{todaySchedule.nextClass.subjectCode}</strong> ({todaySchedule.nextClass.startTime.slice(0, 5)}–{todaySchedule.nextClass.endTime.slice(0, 5)} · {todaySchedule.nextClass.classroomCode})
            </p>
          ) : (
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              {todaySchedule?.slots && todaySchedule.slots.length > 0
                ? `${todaySchedule.slots.length} class(es) scheduled today.`
                : 'No published classes scheduled for today.'}
            </p>
          )}
        </div>
        <div className="bento-card p-5 space-y-1.5">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2 text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              <ClipboardCheck className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
              Attendance &amp; Marks Quick Access
            </div>
            <Link to="/teacher/attendance" className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
              Mark Attendance →
            </Link>
          </div>
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            Manage live class attendance, 24-hour correction requests, class swaps, and internal assessment marks.
          </p>
        </div>
      </div>
    </div>
  );
}
