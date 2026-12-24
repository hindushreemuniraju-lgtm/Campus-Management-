import { Bar, BarChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { Calendar, Clock, FileText } from 'lucide-react';
import { PreviewDashboardShell } from '../../components/dashboard/PreviewDashboardShell';
import { AttendanceRing } from '../../components/ui/AttendanceRing';

const FICTIONAL_MARKS = [
  { subject: 'Java', score: 27 },
  { subject: 'DBMS', score: 24 },
  { subject: 'OS', score: 26 },
  { subject: 'CN', score: 22 },
];

export function StudentPreviewPage() {
  return (
    <PreviewDashboardShell
      roleLabel="Student"
      userName="Rahul Kumar (Fictional)"
      userIdentifier="USN: 1XX26CS001"
      navItems={[
        { label: 'Overview', active: true },
        { label: 'Attendance' },
        { label: 'Internal Marks' },
        { label: 'Timetable' },
        { label: 'Correction Requests' },
      ]}
    >
      <div className="grid grid-cols-1 gap-5 md:grid-cols-3">
        <div className="bento-card p-6 flex items-center justify-between">
          <div>
            <p className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
              Overall Attendance
            </p>
            <h2 className="mt-1 text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
              88%
            </h2>
            <p className="mt-1 text-xs" style={{ color: 'var(--status-warning)' }}>
              Eligible (VTU 85% min — close to 90% safe band)
            </p>
          </div>
          <AttendanceRing percentage={88} label="Eligible" size={82} />
        </div>

        <div className="bento-card p-6 space-y-2">
          <div className="flex items-center gap-2 text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
            <Calendar className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
            Today&apos;s Next Class
          </div>
          <h2 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>
            Java Programming (CS301)
          </h2>
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            10:30 AM – 11:25 AM &bull; Room LH-204 &bull; Prof. Kumar
          </p>
        </div>

        <div className="bento-card p-6 space-y-2">
          <div className="flex items-center gap-2 text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
            <Clock className="h-4 w-4" style={{ color: 'var(--status-warning)' }} />
            Correction Request Window
          </div>
          <h2 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>
            1 Pending Request
          </h2>
          <p className="text-xs" style={{ color: 'var(--status-warning)' }}>
            18h 20m left before permanent lock
          </p>
        </div>

        <div className="bento-card p-6 md:col-span-2">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
              Internal Test Marks (Out of 30 — Fictional)
            </h2>
            <FileText className="h-4 w-4" style={{ color: 'var(--text-secondary)' }} />
          </div>
          <div className="h-56 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={FICTIONAL_MARKS}>
                <XAxis dataKey="subject" stroke="var(--text-secondary)" fontSize={12} />
                <YAxis domain={[0, 30]} stroke="var(--text-secondary)" fontSize={12} />
                <Tooltip />
                <Bar dataKey="score" fill="var(--brand-primary)" radius={[8, 8, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="bento-card p-6 space-y-3">
          <h2 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
            Subject Attendance
          </h2>
          {[
            { name: 'Java Programming', pct: 92 },
            { name: 'Database Systems', pct: 85 },
            { name: 'Operating Systems', pct: 87 },
          ].map((sub) => (
            <div key={sub.name} className="space-y-1">
              <div className="flex justify-between text-xs font-medium">
                <span style={{ color: 'var(--text-primary)' }}>{sub.name}</span>
                <span style={{ color: 'var(--text-secondary)' }}>{sub.pct}%</span>
              </div>
              <div
                className="h-2 w-full rounded-full overflow-hidden"
                style={{ backgroundColor: 'var(--bg-elevated)' }}
              >
                <div
                  className="h-full rounded-full"
                  style={{ width: `${sub.pct}%`, backgroundColor: 'var(--brand-primary)' }}
                />
              </div>
            </div>
          ))}
        </div>
      </div>
    </PreviewDashboardShell>
  );
}
