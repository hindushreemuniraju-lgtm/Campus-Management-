import { useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeft,
  Bell,
  ChevronLeft,
  ChevronRight,
  Menu,
  X,
} from 'lucide-react';
import { ThemeSwitcher } from '../common/ThemeSwitcher';
import { AppearancePanel } from '../common/AppearancePanel';
import { SmartCampusLogo } from '../common/SmartCampusLogo';

interface PreviewDashboardShellProps {
  roleLabel: 'Student' | 'Teacher' | 'Admin';
  userName: string;
  userIdentifier: string;
  navItems: { label: string; active?: boolean }[];
  children: ReactNode;
}

export function PreviewDashboardShell({
  roleLabel,
  userName,
  userIdentifier,
  navItems,
  children,
}: PreviewDashboardShellProps) {
  const [collapsed, setCollapsed] = useState(false);
  const [mobileMenu, setMobileMenu] = useState(false);

  return (
    <div className="min-h-screen flex flex-col" style={{ backgroundColor: 'var(--bg-main)' }}>
      {/* Clear Phase 1 Fictional Preview Banner */}
      <div
        role="note"
        className="px-4 py-2 text-center text-xs font-semibold flex items-center justify-center gap-2 border-b"
        style={{
          backgroundColor: 'var(--status-warning-soft)',
          color: 'var(--status-warning)',
          borderColor: 'var(--border-subtle)',
        }}
      >
        <AlertTriangle className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
        <span>
          PHASE 1 UI PREVIEW — Fictional sample data only. Live {roleLabel.toLowerCase()} modules
          will be implemented in Phase 5+.
        </span>
      </div>

      <div className="flex flex-1">
        {/* Desktop Collapsible Sidebar */}
        <aside
          className={`hidden lg:flex flex-col border-r transition-all duration-200 ${
            collapsed ? 'w-20' : 'w-64'
          }`}
          style={{
            backgroundColor: 'var(--bg-card)',
            borderColor: 'var(--border-subtle)',
          }}
        >
          <div className="flex items-center justify-between p-4 border-b" style={{ borderColor: 'var(--border-subtle)' }}>
            <SmartCampusLogo size={32} showText={!collapsed} />
            <button
              type="button"
              onClick={() => setCollapsed((prev) => !prev)}
              aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
              className="rounded-lg p-1.5 border"
              style={{
                borderColor: 'var(--border-subtle)',
                color: 'var(--text-secondary)',
              }}
            >
              {collapsed ? <ChevronRight className="h-4 w-4" /> : <ChevronLeft className="h-4 w-4" />}
            </button>
          </div>

          <nav aria-label={`${roleLabel} preview navigation`} className="flex-1 p-3 space-y-1">
            {navItems.map((item) => (
              <div
                key={item.label}
                className="rounded-xl px-3 py-2.5 text-sm font-medium truncate"
                style={{
                  backgroundColor: item.active ? 'var(--brand-soft)' : 'transparent',
                  color: item.active ? 'var(--brand-primary)' : 'var(--text-secondary)',
                }}
              >
                {collapsed ? item.label.slice(0, 2).toUpperCase() : item.label}
              </div>
            ))}
          </nav>

          <div className="p-3 border-t" style={{ borderColor: 'var(--border-subtle)' }}>
            <Link
              to="/"
              className="flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-semibold"
              style={{ color: 'var(--text-secondary)' }}
            >
              <ArrowLeft className="h-4 w-4 shrink-0" />
              {!collapsed && <span>Back to Home</span>}
            </Link>
          </div>
        </aside>

        {/* Main Content Area */}
        <div className="flex-1 flex flex-col min-w-0">
          <header
            className="sticky top-0 z-30 glass-surface border-x-0 border-t-0 px-4 py-3 sm:px-6 flex items-center justify-between gap-3"
          >
            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={() => setMobileMenu(true)}
                aria-label="Open preview menu"
                className="lg:hidden rounded-xl p-2 border"
                style={{
                  borderColor: 'var(--border-subtle)',
                  color: 'var(--text-primary)',
                }}
              >
                <Menu className="h-5 w-5" />
              </button>
              <div>
                <p className="text-xs font-medium" style={{ color: 'var(--text-secondary)' }}>
                  {roleLabel} Portal Preview
                </p>
                <h1 className="text-sm sm:text-base font-bold truncate" style={{ color: 'var(--text-primary)' }}>
                  {userName} ({userIdentifier})
                </h1>
              </div>
            </div>

            <div className="flex items-center gap-2 sm:gap-3">
              <AppearancePanel />
              <ThemeSwitcher />
              <button
                type="button"
                aria-label="Notifications placeholder"
                className="rounded-full p-2 border"
                style={{
                  backgroundColor: 'var(--bg-card)',
                  borderColor: 'var(--border-subtle)',
                  color: 'var(--text-secondary)',
                }}
              >
                <Bell className="h-4 w-4" />
              </button>
            </div>
          </header>

          {mobileMenu && (
            <div className="fixed inset-0 z-50 lg:hidden flex">
              <div
                className="w-64 p-4 flex flex-col justify-between border-r"
                style={{
                  backgroundColor: 'var(--bg-card)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                <div className="space-y-4">
                  <div className="flex items-center justify-between">
                    <SmartCampusLogo size={30} />
                    <button
                      type="button"
                      onClick={() => setMobileMenu(false)}
                      aria-label="Close preview menu"
                      className="p-1.5"
                    >
                      <X className="h-5 w-5" />
                    </button>
                  </div>
                  <div className="space-y-1">
                    {navItems.map((item) => (
                      <div
                        key={item.label}
                        className="rounded-xl px-3 py-2 text-sm font-medium"
                        style={{
                          backgroundColor: item.active ? 'var(--brand-soft)' : 'transparent',
                          color: item.active ? 'var(--brand-primary)' : 'var(--text-secondary)',
                        }}
                      >
                        {item.label}
                      </div>
                    ))}
                  </div>
                </div>
                <Link
                  to="/"
                  onClick={() => setMobileMenu(false)}
                  className="inline-flex items-center gap-2 text-sm font-semibold"
                  style={{ color: 'var(--brand-primary)' }}
                >
                  <ArrowLeft className="h-4 w-4" />
                  Back to Home
                </Link>
              </div>
              <div
                className="flex-1 bg-black/40"
                onClick={() => setMobileMenu(false)}
                aria-hidden="true"
              />
            </div>
          )}

          <main className="flex-1 p-4 sm:p-6 lg:p-8 max-w-7xl w-full mx-auto">
            {children}
          </main>
        </div>
      </div>
    </div>
  );
}
