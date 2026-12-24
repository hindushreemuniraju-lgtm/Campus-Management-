import { Link } from 'react-router-dom';
import { SmartCampusLogo } from '../common/SmartCampusLogo';

export function Footer() {
  return (
    <footer
      className="mt-16 border-t py-10"
      style={{
        backgroundColor: 'var(--bg-card)',
        borderColor: 'var(--border-subtle)',
      }}
    >
      <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 gap-8 md:grid-cols-3">
          <div className="space-y-3">
            <SmartCampusLogo size={32} />
            <p className="text-sm leading-relaxed" style={{ color: 'var(--text-secondary)' }}>
              Production-oriented campus management platform for attendance, internal marks,
              timetables, and parent communication.
            </p>
          </div>

          <div className="space-y-2">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Navigation
            </h3>
            <ul className="space-y-1.5 text-sm" style={{ color: 'var(--text-secondary)' }}>
              <li><Link to="/" className="hover:underline">Home</Link></li>
              <li><Link to="/preview/student" className="hover:underline">Student Preview</Link></li>
              <li><Link to="/preview/teacher" className="hover:underline">Teacher Preview</Link></li>
              <li><Link to="/preview/admin" className="hover:underline">Admin Preview</Link></li>
            </ul>
          </div>

          <div className="space-y-2">
            <h3 className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
              Governance &amp; Status
            </h3>
            <ul className="space-y-1.5 text-sm" style={{ color: 'var(--text-secondary)' }}>
              <li>Privacy Policy — Not yet implemented (Planned)</li>
              <li>Support Desk — Not yet implemented (Planned)</li>
              <li>Phase 1: Foundation &amp; Animated UI</li>
            </ul>
          </div>
        </div>

        <div
          className="mt-8 border-t pt-6 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs"
          style={{
            borderColor: 'var(--border-subtle)',
            color: 'var(--text-secondary)',
          }}
        >
          <p>&copy; {new Date().getFullYear()} SmartCampus. All rights reserved.</p>
          <p>Fictional preview data only. Authentication &amp; live modules arrive in Phases 4–10.</p>
        </div>
      </div>
    </footer>
  );
}
