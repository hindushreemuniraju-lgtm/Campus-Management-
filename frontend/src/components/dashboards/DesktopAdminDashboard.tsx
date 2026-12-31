import { Link } from 'react-router-dom';
import {
  BookOpen,
  Building2,
  ClipboardList,
  FileSpreadsheet,
  GraduationCap,
  KeyRound,
  UserCheck,
  Users,
} from 'lucide-react';
import { Bar, BarChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { StatCard } from '../dashboard/StatCard';
import type { AdminDashboardViewProps } from './dashboardTypes';

export function DesktopAdminDashboard({ data }: AdminDashboardViewProps) {
  return (
    <div data-testid="desktop-admin-dashboard" className="space-y-6">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard
          label="Registered Students"
          value={data.totalStudents}
          subtitle={`${data.activeStudents} active academic profiles (${data.recentRegistrations7Days} in 7d)`}
          icon={GraduationCap}
        />
        <StatCard
          label="Registered Faculty"
          value={data.totalTeachers}
          subtitle={`${data.activeDepartments} active departments`}
          icon={Users}
        />
        <StatCard
          label="Catalog Subjects"
          value={data.totalSubjects}
          subtitle="Available across curricula"
          icon={BookOpen}
        />
        <StatCard
          label="Activated Login Accounts"
          value={data.activeUserAccounts}
          subtitle={`${data.pendingActivations} pending activation • ${data.disabledUserAccounts} disabled`}
          icon={UserCheck}
        />
      </div>

      {/* Analytics Bento Grid */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <div className="bento-card p-6 space-y-4">
          <div>
            <h2 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
              Active Students by Department
            </h2>
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              Derived from active PostgreSQL enrollments
            </p>
          </div>
          {data.studentsByDepartment.length === 0 ? (
            <p className="text-sm py-10 text-center" style={{ color: 'var(--text-secondary)' }}>
              No active student enrollments recorded yet.
            </p>
          ) : (
            <>
              <div className="h-56 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.studentsByDepartment}>
                    <XAxis dataKey="label" stroke="var(--text-secondary)" fontSize={12} />
                    <YAxis allowDecimals={false} stroke="var(--text-secondary)" fontSize={12} />
                    <Tooltip />
                    <Bar dataKey="count" fill="var(--brand-primary)" radius={[8, 8, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
              <p className="sr-only">
                {data.studentsByDepartment.map((d) => `${d.label}: ${d.count}`).join(', ')}
              </p>
            </>
          )}
        </div>

        <div className="bento-card p-6 space-y-4">
          <div>
            <h2 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
              Active Students by Semester &amp; Account Status
            </h2>
            <p className="text-xs" style={{ color: 'var(--text-secondary)' }}>
              Distinguishes academic profiles from activated user logins
            </p>
          </div>
          {data.studentsBySemester.length === 0 ? (
            <p className="text-sm py-10 text-center" style={{ color: 'var(--text-secondary)' }}>
              No semester enrollments recorded yet.
            </p>
          ) : (
            <div className="h-56 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.studentsBySemester}>
                  <XAxis dataKey="label" stroke="var(--text-secondary)" fontSize={12} />
                  <YAxis allowDecimals={false} stroke="var(--text-secondary)" fontSize={12} />
                  <Tooltip />
                  <Bar dataKey="count" fill="var(--brand-secondary)" radius={[8, 8, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          )}
          <div className="flex flex-wrap gap-3 pt-1 text-xs" style={{ color: 'var(--text-secondary)' }}>
            {data.accountsByStatus.map((item) => (
              <span key={item.label} className="rounded-full px-2.5 py-1 border" style={{ borderColor: 'var(--border-subtle)' }}>
                {item.label}: <strong style={{ color: 'var(--text-primary)' }}>{item.count}</strong>
              </span>
            ))}
          </div>
        </div>
      </div>

      {/* Quick Actions */}
      <div className="bento-card p-6 space-y-3">
        <h2 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
          Quick Actions
        </h2>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {[
            { title: 'Student Directory', to: '/admin/students', icon: GraduationCap },
            { title: 'Teacher Directory', to: '/admin/teachers', icon: Users },
            { title: 'Academic Structure', to: '/admin/academics', icon: Building2 },
            { title: 'Faculty Assignments', to: '/admin/assignments', icon: ClipboardList },
            { title: 'Bulk Student Import', to: '/admin/import', icon: FileSpreadsheet },
            { title: 'Accounts & Audit Logs', to: '/admin/accounts', icon: KeyRound },
          ].map((action) => {
            const Icon = action.icon;
            return (
              <Link
                key={action.to}
                to={action.to}
                className="flex items-center gap-3 rounded-xl p-3.5 border transition-colors"
                style={{ backgroundColor: 'var(--bg-elevated)', borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
              >
                <Icon className="h-4 w-4 shrink-0" style={{ color: 'var(--brand-primary)' }} />
                <span className="text-xs font-semibold">{action.title}</span>
              </Link>
            );
          })}
        </div>
      </div>
    </div>
  );
}
