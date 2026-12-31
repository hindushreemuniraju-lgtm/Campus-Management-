import { useEffect, useState, type ReactNode } from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
  Bell,
  ChevronLeft,
  ChevronRight,
  Download,
  KeyRound,
  LogOut,
  Menu,
  WifiOff,
  X,
  type LucideIcon,
} from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import { useAuth } from '../../context/authContextValue';
import { useOnlineStatus } from '../../hooks/useOnlineStatus';
import { apiRequest } from '../../services/apiClient';
import { AppearancePanel } from '../common/AppearancePanel';
import { SmartCampusLogo } from '../common/SmartCampusLogo';
import { ThemeSwitcher } from '../common/ThemeSwitcher';
import {
  ADMIN_BOTTOM_NAV_ITEMS,
  ADMIN_NAV_ITEMS,
  STUDENT_BOTTOM_NAV_ITEMS,
  STUDENT_NAV_ITEMS,
  TEACHER_BOTTOM_NAV_ITEMS,
  TEACHER_NAV_ITEMS,
} from './roleNavItems';

export interface NavItem {
  label: string;
  to: string;
  icon: LucideIcon;
}

interface AuthenticatedShellProps {
  roleTitle: string;
  userTitle: string;
  navItems: NavItem[];
  children: ReactNode;
}

export function AuthenticatedShell({
  roleTitle,
  userTitle,
  navItems,
  children,
}: AuthenticatedShellProps) {
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [installPrompt, setInstallPrompt] = useState<{
    prompt: () => Promise<void>;
    userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
  } | null>(null);
  const [installDismissed, setInstallDismissed] = useState(false);
  const location = useLocation();
  const { user, logout } = useAuth();
  const online = useOnlineStatus();
  const isStudent = navItems === STUDENT_NAV_ITEMS;
  const bottomNavItems =
    navItems === ADMIN_NAV_ITEMS
      ? ADMIN_BOTTOM_NAV_ITEMS
      : navItems === TEACHER_NAV_ITEMS
        ? TEACHER_BOTTOM_NAV_ITEMS
        : navItems === STUDENT_NAV_ITEMS
          ? STUDENT_BOTTOM_NAV_ITEMS
          : navItems.slice(0, 4);

  useEffect(() => {
    if (!user) {
      setUnreadCount(0);
      return;
    }
    let cancelled = false;
    let activeController: AbortController | null = null;

    const fetchUnread = () => {
      activeController?.abort();
      const controller = new AbortController();
      activeController = controller;
      apiRequest<{ unreadCount: number }>('/notifications/unread-count', {
        signal: controller.signal,
      })
        .then((res) => {
          if (!cancelled && typeof res?.unreadCount === 'number') {
            setUnreadCount(res.unreadCount);
          }
        })
        .catch(() => {});
    };

    fetchUnread();
    const timer = window.setInterval(fetchUnread, 30000);
    return () => {
      cancelled = true;
      activeController?.abort();
      window.clearInterval(timer);
    };
  }, [user]);

  useEffect(() => {
    const handler = (event: Event) => {
      event.preventDefault();
      setInstallPrompt(
        event as unknown as {
          prompt: () => Promise<void>;
          userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
        },
      );
    };
    window.addEventListener('beforeinstallprompt', handler);
    return () => window.removeEventListener('beforeinstallprompt', handler);
  }, []);

  return (
    <div className="min-h-screen flex overflow-x-hidden" style={{ backgroundColor: 'var(--bg-main)' }}>
      {/* Desktop Collapsible Sidebar */}
      <aside
        className={`hidden lg:flex flex-col border-r transition-all duration-200 shrink-0 ${
          collapsed ? 'w-20' : 'w-64'
        }`}
        style={{
          backgroundColor: 'var(--bg-card)',
          borderColor: 'var(--border-subtle)',
        }}
      >
        <div
          className="flex items-center justify-between p-4 border-b"
          style={{ borderColor: 'var(--border-subtle)' }}
        >
          <Link to="/" className="rounded-xl">
            <SmartCampusLogo size={32} showText={!collapsed} />
          </Link>
          <button
            type="button"
            onClick={() => setCollapsed((p) => !p)}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            className="rounded-lg p-1.5 border"
            style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-secondary)' }}
          >
            {collapsed ? <ChevronRight className="h-4 w-4" /> : <ChevronLeft className="h-4 w-4" />}
          </button>
        </div>

        <nav aria-label={`${roleTitle} navigation`} className="flex-1 p-3 space-y-1">
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = location.pathname === item.to;
            return (
              <Link
                key={item.to}
                to={item.to}
                title={item.label}
                className="flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition-colors"
                style={{
                  backgroundColor: active ? 'var(--brand-soft)' : 'transparent',
                  color: active ? 'var(--brand-primary)' : 'var(--text-secondary)',
                }}
              >
                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                {!collapsed && <span className="truncate">{item.label}</span>}
              </Link>
            );
          })}
        </nav>

        <div className="p-3 border-t space-y-1" style={{ borderColor: 'var(--border-subtle)' }}>
          <Link
            to="/change-password"
            className="flex items-center gap-3 rounded-xl px-3 py-2 text-xs font-medium"
            style={{ color: 'var(--text-secondary)' }}
          >
            <KeyRound className="h-4 w-4 shrink-0" aria-hidden="true" />
            {!collapsed && <span>Change Password</span>}
          </Link>
          <button
            type="button"
            onClick={() => void logout()}
            className="w-full flex items-center gap-3 rounded-xl px-3 py-2 text-xs font-semibold"
            style={{ color: 'var(--status-error)' }}
          >
            <LogOut className="h-4 w-4 shrink-0" aria-hidden="true" />
            {!collapsed && <span>Sign Out</span>}
          </button>
        </div>
      </aside>

      {/* Main Content Column */}
      <div className="flex-1 flex flex-col min-w-0">
        <header className="sticky top-0 z-30 glass-surface border-x-0 border-t-0 px-4 py-3 pt-[max(0.75rem,env(safe-area-inset-top))] sm:px-6 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="Open navigation drawer"
              className="lg:hidden rounded-xl p-2 border"
              style={{ borderColor: 'var(--border-subtle)', color: 'var(--text-primary)' }}
            >
              <Menu className="h-5 w-5" />
            </button>
            <div className="min-w-0">
              <p className="text-[11px] font-semibold uppercase tracking-wider" style={{ color: 'var(--brand-primary)' }}>
                {roleTitle}
              </p>
              <h1 className="text-sm sm:text-base font-bold truncate" style={{ color: 'var(--text-primary)' }}>
                {userTitle}
              </h1>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <AppearancePanel />
            <ThemeSwitcher />
            <Link
              to="/notifications"
              title="Notifications"
              aria-label={`Notifications${unreadCount > 0 ? ` (${unreadCount} unread)` : ''}`}
              className="relative inline-flex rounded-full p-2 border"
              style={{
                backgroundColor: 'var(--bg-card)',
                borderColor: 'var(--border-subtle)',
                color: 'var(--text-secondary)',
              }}
            >
              <Bell className="h-4 w-4" />
              {unreadCount > 0 && (
                <span
                  className="absolute -top-1 -right-1 min-w-[18px] h-[18px] px-1 rounded-full text-[10px] font-bold text-white flex items-center justify-center"
                  style={{ backgroundColor: 'var(--status-error)' }}
                >
                  {unreadCount > 99 ? '99+' : unreadCount}
                </span>
              )}
            </Link>
            <button
              type="button"
              onClick={() => void logout()}
              className="lg:hidden rounded-xl px-2.5 py-1.5 text-xs font-semibold text-white"
              style={{ backgroundColor: 'var(--status-error)' }}
            >
              Sign Out
            </button>
          </div>
        </header>

        {/* Mobile Drawer */}
        <AnimatePresence>
          {mobileOpen && (
            <div className="fixed inset-0 z-50 lg:hidden flex">
              <motion.div
                initial={{ x: -260 }}
                animate={{ x: 0 }}
                exit={{ x: -260 }}
                transition={{ duration: 0.2 }}
                className="w-64 p-4 flex flex-col justify-between border-r"
                style={{ backgroundColor: 'var(--bg-card)', borderColor: 'var(--border-subtle)' }}
              >
                <div className="space-y-4">
                  <div className="flex items-center justify-between">
                    <SmartCampusLogo size={30} />
                    <button
                      type="button"
                      onClick={() => setMobileOpen(false)}
                      aria-label="Close navigation drawer"
                      className="p-1.5"
                    >
                      <X className="h-5 w-5" />
                    </button>
                  </div>
                  <nav className="space-y-1">
                    {navItems.map((item) => {
                      const Icon = item.icon;
                      const active = location.pathname === item.to;
                      return (
                        <Link
                          key={item.to}
                          to={item.to}
                          onClick={() => setMobileOpen(false)}
                          className="flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium"
                          style={{
                            backgroundColor: active ? 'var(--brand-soft)' : 'transparent',
                            color: active ? 'var(--brand-primary)' : 'var(--text-secondary)',
                          }}
                        >
                          <Icon className="h-4 w-4" />
                          <span>{item.label}</span>
                        </Link>
                      );
                    })}
                  </nav>
                </div>
                <div className="space-y-2 border-t pt-3" style={{ borderColor: 'var(--border-subtle)' }}>
                  <Link
                    to="/change-password"
                    onClick={() => setMobileOpen(false)}
                    className="flex items-center gap-2 text-xs font-medium"
                    style={{ color: 'var(--text-secondary)' }}
                  >
                    <KeyRound className="h-4 w-4" /> Change Password
                  </Link>
                  <button
                    type="button"
                    onClick={() => void logout()}
                    className="flex items-center gap-2 text-xs font-semibold"
                    style={{ color: 'var(--status-error)' }}
                  >
                    <LogOut className="h-4 w-4" /> Sign Out
                  </button>
                </div>
              </motion.div>
              <div
                className="flex-1 bg-black/40"
                onClick={() => setMobileOpen(false)}
                aria-hidden="true"
              />
            </div>
          )}
        </AnimatePresence>

        {!online && (
          <div
            role="status"
            className="mx-4 mt-3 sm:mx-6 rounded-xl border px-3 py-2 text-xs flex items-center gap-2"
            style={{ borderColor: 'var(--status-warning)', color: 'var(--status-warning)', backgroundColor: 'var(--bg-card)' }}
          >
            <WifiOff className="h-4 w-4 shrink-0" />
            <span>You are currently offline. Confidential student records are not cached locally; reconnect to sync live data.</span>
          </div>
        )}

        {installPrompt && !installDismissed && (
          <div
            role="region"
            aria-label="Install SmartCampus app"
            className="mx-4 mt-3 sm:mx-6 rounded-xl border px-3 py-2 text-xs flex items-center justify-between gap-2"
            style={{ borderColor: 'var(--border-subtle)', backgroundColor: 'var(--bg-card)', color: 'var(--text-primary)' }}
          >
            <span className="truncate">Install SmartCampus for quick home-screen access.</span>
            <div className="flex items-center gap-1.5 shrink-0">
              <button
                type="button"
                onClick={() => {
                  void installPrompt.prompt().then(() => installPrompt.userChoice).then(() => setInstallPrompt(null));
                }}
                className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1.5 text-xs font-semibold text-white min-h-[36px]"
                style={{ backgroundColor: 'var(--brand-primary)' }}
              >
                <Download className="h-3.5 w-3.5" /> Install
              </button>
              <button
                type="button"
                onClick={() => setInstallDismissed(true)}
                aria-label="Dismiss install prompt"
                className="p-1.5 rounded-lg"
                style={{ color: 'var(--text-secondary)' }}
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          </div>
        )}

        <motion.main
          key={location.pathname}
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.2 }}
          className="flex-1 p-4 pb-24 sm:p-6 lg:p-8 lg:pb-8 max-w-7xl w-full mx-auto"
        >
          {children}
        </motion.main>

        {/* Mobile Bottom Navigation */}
        <nav
          aria-label={`${roleTitle} mobile bottom navigation`}
          className="lg:hidden fixed bottom-0 inset-x-0 z-30 glass-surface border-x-0 border-b-0 px-2 pt-1.5 pb-[max(0.5rem,env(safe-area-inset-bottom))] flex items-center justify-around gap-1 print:hidden"
        >
          {bottomNavItems.map((item) => {
            const Icon = item.icon;
            const active = location.pathname === item.to;
            return (
              <Link
                key={item.to}
                to={item.to}
                className="flex flex-col items-center justify-center min-h-[44px] min-w-[56px] rounded-xl px-2 py-1 text-[11px] font-medium"
                style={{
                  color: active ? 'var(--brand-primary)' : 'var(--text-secondary)',
                  backgroundColor: active ? 'var(--brand-soft)' : 'transparent',
                }}
              >
                <Icon className="h-4 w-4 mb-0.5" aria-hidden="true" />
                <span className="truncate max-w-[68px]">{item.label}</span>
              </Link>
            );
          })}
          {!isStudent && (
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="More navigation options"
              className="flex flex-col items-center justify-center min-h-[44px] min-w-[56px] rounded-xl px-2 py-1 text-[11px] font-medium"
              style={{ color: 'var(--text-secondary)' }}
            >
              <Menu className="h-4 w-4 mb-0.5" aria-hidden="true" />
              <span>More</span>
            </button>
          )}
        </nav>
      </div>
    </div>
  );
}
