import { useState } from 'react';
import { AlertTriangle, Clock, Coffee, MapPin, User, X } from 'lucide-react';
import { motion } from 'motion/react';
import {
  TEACHING_DAYS,
  type DayOfWeek,
  type PeriodDto,
  type ScheduleSlotDto,
  type TimetableConflictDto,
  type TimetableStatus,
} from '../../types/timetable';

export function TimetableVersionBadge({ status, version }: { status: TimetableStatus; version?: number }) {
  const color =
    status === 'PUBLISHED'
      ? 'var(--status-success)'
      : status === 'DRAFT'
        ? 'var(--status-warning)'
        : 'var(--text-secondary)';

  return (
    <span
      className="inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold"
      style={{ borderColor: color, color }}
    >
      {version !== undefined ? `v${version} · ` : ''}
      {status}
    </span>
  );
}

export function ConflictAlert({ conflicts }: { conflicts: TimetableConflictDto[] }) {
  if (conflicts.length === 0) return null;
  return (
    <div
      role="alert"
      className="bento-card p-4 space-y-2"
      style={{ borderColor: 'var(--status-error)' }}
    >
      <div className="flex items-center gap-2 text-sm font-semibold" style={{ color: 'var(--status-error)' }}>
        <AlertTriangle className="h-4 w-4" />
        {conflicts.length} Scheduling Conflict{conflicts.length > 1 ? 's' : ''} Detected
      </div>
      <ul className="space-y-1 text-xs" style={{ color: 'var(--text-primary)' }}>
        {conflicts.map((c, idx) => (
          <li key={`${c.conflictType}-${c.dayOfWeek}-${idx}`}>
            <strong>[{c.conflictType}]</strong> {c.dayOfWeek} {c.startTime.slice(0, 5)}–{c.endTime.slice(0, 5)}: {c.message}
          </li>
        ))}
      </ul>
    </div>
  );
}

export function ClassDetailsDialog({
  slot,
  onClose,
}: {
  slot: ScheduleSlotDto | null;
  onClose: () => void;
}) {
  if (!slot) return null;
  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Class details"
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4 backdrop-blur-sm"
    >
      <motion.div
        initial={{ opacity: 0, scale: 0.96 }}
        animate={{ opacity: 1, scale: 1 }}
        className="bento-card w-full max-w-md p-6 space-y-4"
      >
        <div className="flex items-start justify-between gap-3">
          <div>
            <p className="text-xs font-semibold" style={{ color: 'var(--brand-primary)' }}>
              {slot.subjectCode} · {slot.classType}
            </p>
            <h3 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>
              {slot.subjectName}
            </h3>
          </div>
          <button type="button" onClick={onClose} aria-label="Close class details">
            <X className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
          </button>
        </div>

        <div className="space-y-2 text-sm" style={{ color: 'var(--text-secondary)' }}>
          <div className="flex items-center gap-2">
            <Clock className="h-4 w-4" />
            <span>
              {slot.dayOfWeek} · {(slot.blockStartTime ?? slot.startTime).slice(0, 5)} – {(slot.blockEndTime ?? slot.endTime).slice(0, 5)} ({slot.periodLabel})
            </span>
          </div>
          <div className="flex items-center gap-2">
            <MapPin className="h-4 w-4" />
            <span>
              {slot.classroomCode} ({slot.classroomName})
            </span>
          </div>
          <div className="flex items-center gap-2">
            <User className="h-4 w-4" />
            <span>
              {slot.facultyId ? `${slot.lecturerName} (${slot.facultyId})` : slot.lecturerName}
              {slot.coFacultyLabels && slot.coFacultyLabels.length > 0 ? ` + ${slot.coFacultyLabels.join(' + ')}` : ''}
            </span>
          </div>
          <p className="text-xs pt-1">
            {slot.departmentCode} · Semester {slot.semesterNumber} · Section {slot.sectionName}
          </p>
        </div>
      </motion.div>
    </div>
  );
}

export function WeeklyTimetableGrid({
  periods,
  slots,
  highlightDay,
}: {
  periods: PeriodDto[];
  slots: ScheduleSlotDto[];
  highlightDay?: DayOfWeek;
}) {
  const [selected, setSelected] = useState<ScheduleSlotDto | null>(null);

  return (
    <>
      <div className="hidden md:block overflow-x-auto bento-card p-4 print:border print:shadow-none">
        <table className="w-full border-collapse text-left text-xs">
          <thead>
            <tr className="border-b" style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}>
              <th className="py-2.5 pr-3 font-semibold w-36">Period / Time</th>
              {TEACHING_DAYS.map((day) => (
                <th
                  key={day}
                  className="py-2.5 px-2 font-semibold"
                  style={{
                    color: highlightDay === day ? 'var(--brand-primary)' : 'var(--text-secondary)',
                  }}
                >
                  {day.slice(0, 3)}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {periods.map((period) => {
              if (period.periodType === 'BREAK') {
                return (
                  <tr
                    key={period.id}
                    className="border-b"
                    style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)' }}
                  >
                    <td className="py-2 pr-3 font-medium" style={{ color: 'var(--text-secondary)' }}>
                      <div>{period.label}</div>
                      <div className="text-[11px]">
                        {period.startTime.slice(0, 5)}–{period.endTime.slice(0, 5)}
                      </div>
                    </td>
                    <td colSpan={TEACHING_DAYS.length} className="py-2 px-2 text-center font-medium" style={{ color: 'var(--text-secondary)' }}>
                      <span className="inline-flex items-center gap-1.5">
                        <Coffee className="h-3.5 w-3.5" /> Scheduled Break ({period.label})
                      </span>
                    </td>
                  </tr>
                );
              }

              return (
                <tr key={period.id} className="border-b align-top" style={{ borderColor: 'var(--border-subtle)' }}>
                  <td className="py-2.5 pr-3 font-medium" style={{ color: 'var(--text-primary)' }}>
                    <div>{period.label}</div>
                    <div className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>
                      {period.startTime.slice(0, 5)}–{period.endTime.slice(0, 5)}
                    </div>
                  </td>
                  {TEACHING_DAYS.map((day) => {
                    const slot = slots.find(
                      (s) => s.dayOfWeek === day && s.periodNumber === period.periodNumber,
                    );
                    if (!slot) {
                      return (
                        <td key={day} className="py-2 px-1.5">
                          <div
                            className="rounded-xl border border-dashed p-2 text-center text-[11px]"
                            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}
                          >
                            Free
                          </div>
                        </td>
                      );
                    }
                    const isLab = slot.classType === 'LAB';
                    return (
                      <td key={day} className="py-2 px-1.5">
                        <button
                          type="button"
                          onClick={() => setSelected(slot)}
                          className="w-full text-left rounded-xl border p-2.5 transition-transform hover:scale-[1.01] print:border-black"
                          style={{
                            borderColor: slot.currentClass
                              ? 'var(--brand-primary)'
                              : 'var(--border-subtle)',
                            backgroundColor: isLab ? 'var(--brand-soft)' : 'var(--bg-card)',
                          }}
                        >
                          <div className="flex items-center justify-between gap-1">
                            <span className="font-bold" style={{ color: 'var(--text-primary)' }}>
                              {slot.subjectCode}
                            </span>
                            <span className="text-[10px] font-semibold" style={{ color: slot.adjusted ? 'var(--status-warning)' : 'var(--brand-primary)' }}>
                              {slot.adjusted ? 'ADJUSTED' : slot.currentClass ? 'LIVE' : slot.upcomingClass ? 'NEXT' : slot.classType}
                            </span>
                          </div>
                          <div className="truncate font-medium mt-0.5" style={{ color: 'var(--text-primary)' }}>
                            {slot.subjectName}
                          </div>
                          <div className="text-[11px] mt-1" style={{ color: 'var(--text-secondary)' }}>
                            {slot.classroomCode} · {slot.lecturerName}
                            {slot.coFacultyLabels && slot.coFacultyLabels.length > 0
                              ? ` + ${slot.coFacultyLabels.length} co-faculty`
                              : ''}
                          </div>
                          {slot.blockStartTime && slot.blockEndTime && (
                            <div className="text-[10px] mt-0.5" style={{ color: 'var(--brand-primary)' }}>
                              Block: {slot.blockStartTime.slice(0, 5)}–{slot.blockEndTime.slice(0, 5)}
                            </div>
                          )}
                          {slot.adjusted && slot.originalLecturerName && (
                            <div className="text-[10px] mt-0.5 truncate" style={{ color: 'var(--status-warning)' }}>
                              Orig: {slot.originalSubjectCode} ({slot.originalLecturerName})
                            </div>
                          )}
                        </button>
                      </td>
                    );
                  })}
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      {/* Mobile Daily Cards */}
      <div className="md:hidden space-y-3">
        {TEACHING_DAYS.map((day) => {
          const daySlots = slots.filter((s) => s.dayOfWeek === day);
          return (
            <div key={day} className="bento-card p-4 space-y-2">
              <h4 className="text-xs font-bold uppercase tracking-wide" style={{ color: 'var(--brand-primary)' }}>
                {day}
              </h4>
              {daySlots.length === 0 ? (
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>No classes scheduled.</p>
              ) : (
                daySlots.map((slot) => (
                  <button
                    key={slot.timetableEntryId}
                    type="button"
                    onClick={() => setSelected(slot)}
                    className="w-full text-left rounded-xl border p-3 text-xs space-y-1"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  >
                    <div className="flex justify-between font-semibold" style={{ color: 'var(--text-primary)' }}>
                      <span>{slot.subjectCode} — {slot.subjectName}</span>
                      <span>{slot.startTime.slice(0, 5)}–{slot.endTime.slice(0, 5)}</span>
                    </div>
                    <div style={{ color: 'var(--text-secondary)' }}>
                      {slot.classroomCode} · {slot.lecturerName} · {slot.classType}
                    </div>
                  </button>
                ))
              )}
            </div>
          );
        })}
      </div>

      <ClassDetailsDialog slot={selected} onClose={() => setSelected(null)} />
    </>
  );
}

export function DayScheduleList({
  day,
  periods,
  slots,
}: {
  day: DayOfWeek;
  periods: PeriodDto[];
  slots: ScheduleSlotDto[];
}) {
  const [selected, setSelected] = useState<ScheduleSlotDto | null>(null);

  return (
    <div className="bento-card p-5 space-y-3">
      <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
        {day} Schedule
      </h3>
      <div className="space-y-2">
        {periods.map((period) => {
          if (period.periodType === 'BREAK') {
            return (
              <div
                key={period.id}
                className="flex items-center justify-between rounded-xl border px-3.5 py-2.5 text-xs"
                style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-main)', color: 'var(--text-secondary)' }}
              >
                <span className="inline-flex items-center gap-1.5 font-medium">
                  <Coffee className="h-3.5 w-3.5" /> {period.label}
                </span>
                <span>{period.startTime.slice(0, 5)}–{period.endTime.slice(0, 5)}</span>
              </div>
            );
          }
          const slot = slots.find((s) => s.dayOfWeek === day && s.periodNumber === period.periodNumber);
          if (!slot) {
            return (
              <div
                key={period.id}
                className="flex items-center justify-between rounded-xl border border-dashed px-3.5 py-2.5 text-xs"
                style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}
              >
                <span>{period.label} — Free Period</span>
                <span>{period.startTime.slice(0, 5)}–{period.endTime.slice(0, 5)}</span>
              </div>
            );
          }
          return (
            <button
              key={slot.timetableEntryId}
              type="button"
              onClick={() => setSelected(slot)}
              className="w-full text-left flex flex-wrap items-center justify-between gap-2 rounded-xl border px-3.5 py-3 text-sm"
              style={{
                borderColor: slot.currentClass ? 'var(--brand-primary)' : 'var(--border-subtle)',
                backgroundColor: slot.classType === 'LAB' ? 'var(--brand-soft)' : 'var(--bg-card)',
              }}
            >
              <div>
                <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                  {slot.subjectCode} — {slot.subjectName}
                </p>
                <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
                  {slot.classroomCode} · {slot.lecturerName} · {slot.classType}
                </p>
              </div>
              <div className="text-right text-xs">
                <p className="font-semibold" style={{ color: 'var(--text-primary)' }}>
                  {slot.startTime.slice(0, 5)}–{slot.endTime.slice(0, 5)}
                </p>
                {slot.currentClass && (
                  <span className="font-bold" style={{ color: 'var(--brand-primary)' }}>LIVE NOW</span>
                )}
                {!slot.currentClass && slot.upcomingClass && (
                  <span className="font-semibold" style={{ color: 'var(--status-info)' }}>UP NEXT</span>
                )}
              </div>
            </button>
          );
        })}
      </div>
      <ClassDetailsDialog slot={selected} onClose={() => setSelected(null)} />
    </div>
  );
}
