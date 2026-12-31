import { Link } from 'react-router-dom';
import { Building2, CalendarDays, FileSpreadsheet, GraduationCap, KeyRound, ShieldCheck, Users } from 'lucide-react';
import type { AdminDashboardViewProps } from './dashboardTypes';

export function MobileAdminDashboard({ data }: AdminDashboardViewProps) {
  return (
    <div data-testid="mobile-admin-dashboard" className="space-y-4">
      <div className="grid grid-cols-2 gap-3">
        <div className="bento-card p-3.5">
          <p className="text-[11px] font-medium" style={{ color: 'var(--text-secondary)' }}>Students</p>
          <p className="text-xl font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>{data.totalStudents}</p>
          <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>{data.activeStudents} active</p>
        </div>
        <div className="bento-card p-3.5">
          <p className="text-[11px] font-medium" style={{ color: 'var(--text-secondary)' }}>Faculty</p>
          <p className="text-xl font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>{data.totalTeachers}</p>
          <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>{data.activeDepartments} depts</p>
        </div>
        <div className="bento-card p-3.5">
          <p className="text-[11px] font-medium" style={{ color: 'var(--text-secondary)' }}>Subjects</p>
          <p className="text-xl font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>{data.totalSubjects}</p>
          <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>Catalog</p>
        </div>
        <div className="bento-card p-3.5">
          <p className="text-[11px] font-medium" style={{ color: 'var(--text-secondary)' }}>Pending Activations</p>
          <p className="text-xl font-bold mt-0.5" style={{ color: 'var(--text-primary)' }}>{data.pendingActivations}</p>
          <p className="text-[11px]" style={{ color: 'var(--text-secondary)' }}>{data.activeUserAccounts} active logins</p>
        </div>
      </div>

      <div className="bento-card p-4 space-y-3">
        <h2 className="text-xs font-bold uppercase tracking-wide" style={{ color: 'var(--text-secondary)' }}>
          Admin Quick Actions
        </h2>
        <div className="grid grid-cols-2 gap-2.5">
          {[
            { title: 'Students', to: '/admin/students', icon: GraduationCap },
            { title: 'Faculty', to: '/admin/teachers', icon: Users },
            { title: 'Timetable OCR', to: '/admin/timetable/upload', icon: CalendarDays },
            { title: 'Bulk Import', to: '/admin/import', icon: FileSpreadsheet },
            { title: 'Academics', to: '/admin/academics', icon: Building2 },
            { title: 'Approvals', to: '/admin/adjustments', icon: ShieldCheck },
            { title: 'Accounts', to: '/admin/accounts', icon: KeyRound },
          ].map((action) => {
            const Icon = action.icon;
            return (
              <Link
                key={action.to}
                to={action.to}
                className="flex items-center gap-2.5 rounded-xl border px-3 py-3 min-h-[44px]"
                style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-elevated)', color: 'var(--text-primary)' }}
              >
                <Icon className="h-4 w-4 shrink-0" style={{ color: 'var(--brand-primary)' }} />
                <span className="text-xs font-semibold truncate">{action.title}</span>
              </Link>
            );
          })}
        </div>
      </div>
    </div>
  );
}
