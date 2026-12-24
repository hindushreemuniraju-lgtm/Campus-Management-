import { Building2, FileSpreadsheet, ShieldCheck, Users } from 'lucide-react';
import { PreviewDashboardShell } from '../../components/dashboard/PreviewDashboardShell';

export function AdminPreviewPage() {
  return (
    <PreviewDashboardShell
      roleLabel="Admin"
      userName="Campus Administrator (Fictional)"
      userIdentifier="Role: ADMIN"
      navItems={[
        { label: 'Campus Overview', active: true },
        { label: 'Bulk Student Upload' },
        { label: 'Timetable Upload' },
        { label: 'Departments & Subjects' },
        { label: 'Audit Logs' },
      ]}
    >
      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
        {[
          { label: 'Planned Capacity', value: '2,000+ Users', icon: Users },
          { label: 'Departments', value: '6 Active', icon: Building2 },
          { label: 'Bulk Import', value: 'CSV / Excel', icon: FileSpreadsheet },
          { label: 'Audit Trail', value: 'Append-Only', icon: ShieldCheck },
        ].map((stat) => {
          const Icon = stat.icon;
          return (
            <div key={stat.label} className="bento-card p-6 space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  {stat.label}
                </span>
                <Icon className="h-4 w-4" style={{ color: 'var(--brand-primary)' }} />
              </div>
              <p className="text-2xl font-bold" style={{ color: 'var(--text-primary)' }}>
                {stat.value}
              </p>
            </div>
          );
        })}
      </div>
    </PreviewDashboardShell>
  );
}
