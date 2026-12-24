import { CheckSquare, Clock, Users } from 'lucide-react';
import { PreviewDashboardShell } from '../../components/dashboard/PreviewDashboardShell';

export function TeacherPreviewPage() {
  return (
    <PreviewDashboardShell
      roleLabel="Teacher"
      userName="Prof. Kumar (Fictional)"
      userIdentifier="Faculty ID: FAC104"
      navItems={[
        { label: 'Today Classes', active: true },
        { label: 'Mark Attendance' },
        { label: 'Internal Marks' },
        { label: 'Correction Queue' },
        { label: 'Notification History' },
      ]}
    >
      <div className="grid grid-cols-1 gap-5 md:grid-cols-3">
        <div className="bento-card p-6 space-y-2">
          <div className="flex items-center gap-2 text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
            <Users className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
            Assigned Classes Today
          </div>
          <p className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
            3 Sessions
          </p>
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            CSE Sem 3-A, CSE Sem 5-B, Lab Batch 1
          </p>
        </div>

        <div className="bento-card p-6 space-y-2">
          <div className="flex items-center gap-2 text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
            <CheckSquare className="h-4 w-4" style={{ color: 'var(--status-success)' }} />
            Pending Submissions
          </div>
          <p className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
            1 Class
          </p>
          <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
            Period 4 &bull; Java Programming
          </p>
        </div>

        <div className="bento-card p-6 space-y-2">
          <div className="flex items-center gap-2 text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
            <Clock className="h-4 w-4" style={{ color: 'var(--status-warning)' }} />
            24h Correction Queue
          </div>
          <p className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
            2 Requests
          </p>
          <p className="text-xs" style={{ color: 'var(--status-warning)' }}>
            Oldest expires in 05h 12m
          </p>
        </div>
      </div>
    </PreviewDashboardShell>
  );
}
